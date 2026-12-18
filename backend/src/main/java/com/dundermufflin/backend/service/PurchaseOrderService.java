package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class PurchaseOrderService {
    private final PurchaseOrderRepository orders;
    private final SupplierRepository suppliers;
    private final ShipmentRepository shipments;
    private final CatalogService catalog;
    private final StockService stock;
    private final ShipmentService shipmentService;
    private final SupplierProductRepository supplierProducts;

    public PurchaseOrderService(PurchaseOrderRepository orders, SupplierRepository suppliers,
                                ShipmentRepository shipments, CatalogService catalog,
                                StockService stock, ShipmentService shipmentService, SupplierProductRepository supplierProducts) {
        this.orders = orders; this.suppliers = suppliers; this.shipments = shipments;
        this.catalog = catalog; this.stock = stock; this.shipmentService = shipmentService; this.supplierProducts=supplierProducts;
    }

    public record Command(String number, Long supplierId, Long productId, Integer quantity,
                          Integer received, LocalDate expected, PurchaseOrderStatus status,
                          OrderPriority priority, BigDecimal unitCost, String notes, String cancellationReason) {}

    public List<PurchaseOrder> list() { return orders.findAllByOrderByIdDesc(); }
    public PurchaseOrder get(Long id) {
        return orders.findById(id).orElseThrow(() -> ApiException.notFound("Purchase order not found: " + id));
    }
    private PurchaseOrder lock(Long id) {
        return orders.findLockedById(id).orElseThrow(() -> ApiException.notFound("Purchase order not found: " + id));
    }

    @Transactional
    public PurchaseOrder create(Command r) {
        if (r.status() != null && r.status() != PurchaseOrderStatus.DRAFT)
            throw ApiException.conflict("New purchase orders must start Draft");
        if (r.received() != null && r.received() != 0) throw ApiException.conflict("New purchase orders cannot have receipts");
        PurchaseOrder po = new PurchaseOrder();
        apply(po, r, true);
        return orders.saveAndFlush(po);
    }

    @Transactional
    public PurchaseOrder update(Long id, Command r) {
        PurchaseOrder po = lock(id);
        apply(po, r, false);
        PurchaseOrderStatus next = r.status();
        if (next == PurchaseOrderStatus.RECEIVED) {
            // A full-row edit may echo the current cumulative quantity. Explicit receipt endpoint handles
            // arbitrary cumulative quantities; the Received status action always means receipt of all remaining units.
            if (r.received() != null && !r.received().equals(po.getReceivedQuantity())
                    && !r.received().equals(po.getQuantity()))
                throw ApiException.badRequest("Received status requires the full quantity");
            receiveLocked(po, po.getQuantity());
        } else if (next == PurchaseOrderStatus.PARTIALLY_RECEIVED
                || (r.received() != null && !r.received().equals(po.getReceivedQuantity()))) {
            if (r.received() == null) throw ApiException.badRequest("Cumulative received quantity is required");
            if (next != null && next != PurchaseOrderStatus.PARTIALLY_RECEIVED && next != po.getStatus())
                throw ApiException.conflict("Receipt and unrelated status transition cannot be combined");
            if (next == PurchaseOrderStatus.PARTIALLY_RECEIVED && r.received() >= po.getQuantity())
                throw ApiException.badRequest("Partial receipt must leave outstanding quantity");
            receiveLocked(po, r.received());
        } else if (next != null) transition(po, next);
        return orders.saveAndFlush(po);
    }

    @Transactional
    public PurchaseOrder setStatus(Long id, PurchaseOrderStatus status) {
        if (status == null) throw ApiException.badRequest("Status is required");
        PurchaseOrder po = lock(id);
        if (status == PurchaseOrderStatus.RECEIVED) receiveLocked(po, po.getQuantity());
        else transition(po, status);
        return orders.saveAndFlush(po);
    }

    /** Quantity is cumulative, not a delta: retrying the same receipt is safe. */
    @Transactional
    public PurchaseOrder receive(Long id, int cumulativeReceived) {
        PurchaseOrder po = lock(id);
        receiveLocked(po, cumulativeReceived);
        return orders.saveAndFlush(po);
    }

    @Transactional
    public void delete(Long id) {
        PurchaseOrder po = lock(id);
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) throw ApiException.conflict("Only draft purchase orders can be deleted");
        orders.delete(po); orders.flush();
    }

    private void apply(PurchaseOrder po, Command r, boolean create) {
        String number = create || r.number() != null ? ServiceChecks.required(r.number(), "Purchase order number", 60)
                .toUpperCase(Locale.ROOT) : po.getOrderNumber();
        Long supplierId = create || r.supplierId() != null ? r.supplierId() : po.getSupplierId();
        Long productId = create || r.productId() != null ? r.productId() : po.getProductId();
        Integer qty = create || r.quantity() != null ? r.quantity() : po.getQuantity();
        ServiceChecks.positive(qty, "Quantity");
        if (supplierId == null || productId == null) throw ApiException.badRequest("Supplier and product are required");
        if (!create && po.getStatus() != PurchaseOrderStatus.DRAFT
                && (!Objects.equals(number, po.getOrderNumber()) || !Objects.equals(supplierId, po.getSupplierId())
                || !Objects.equals(productId, po.getProductId()) || !Objects.equals(qty, po.getQuantity())
                || (r.unitCost() != null && (po.getUnitCost() == null || r.unitCost().compareTo(po.getUnitCost()) != 0))))
            throw ApiException.conflict("Sent purchase order identity, product, cost and quantity cannot change");
        if (create || !Objects.equals(number, po.getOrderNumber())) {
            boolean duplicate = create ? orders.findByOrderNumberIgnoreCase(number).isPresent()
                    : orders.existsByOrderNumberIgnoreCaseAndIdNot(number, po.getId());
            if (duplicate) throw ApiException.conflict("Purchase order number already exists");
            po.setOrderNumber(number);
        }
        if (create || !Objects.equals(supplierId, po.getSupplierId())) {
            Supplier supplier = suppliers.findById(supplierId).orElseThrow(() -> ApiException.notFound("Supplier not found"));
            if (supplier.getStatus() != SupplierStatus.ACTIVE) throw ApiException.conflict("Supplier is inactive");
            po.setSupplierId(supplierId);
        }
        if (create || !Objects.equals(productId, po.getProductId())) {
            Product p = catalog.requireProduct(productId);
            if (!Boolean.TRUE.equals(p.getActive())) throw ApiException.conflict("Product is inactive");
            po.setProductId(productId);
        }
        po.setQuantity(qty);
        if (r.expected() != null) {
            if (!create && po.getStatus() != PurchaseOrderStatus.DRAFT && po.getStatus() != PurchaseOrderStatus.SENT
                    && !r.expected().equals(po.getExpectedDate()))
                throw ApiException.conflict("Expected date cannot be edited after shipping");
            po.setExpectedDate(r.expected());
        }
        if (r.priority() != null) po.setPriority(r.priority());
        if (r.unitCost() != null) po.setUnitCost(ServiceChecks.decimal(r.unitCost(), "Unit cost", 14, 2, false));
        if (r.notes() != null) po.setNotes(ServiceChecks.optional(r.notes(), "Notes", 2000));
        if (r.cancellationReason() != null) po.setCancellationReason(ServiceChecks.optional(r.cancellationReason(), "Reason", 1000));
    }

    private void transition(PurchaseOrder po, PurchaseOrderStatus next) {
        PurchaseOrderStatus from = po.getStatus();
        if (from == next) return;
        LocalDateTime now = UtcTime.now();
        if (from == PurchaseOrderStatus.DRAFT && next == PurchaseOrderStatus.SENT) {
            Supplier supplier = activeSupplier(po);
            Product p = catalog.lockProduct(po.getProductId());
            if (!Boolean.TRUE.equals(p.getActive())) throw ApiException.conflict("Product is inactive");
            if (po.getExpectedDate() == null)
                po.setExpectedDate(LocalDate.now(ZoneOffset.UTC).plusDays(supplier.getLeadTimeDays()));
            po.setSentAt(now);
        } else if (from == PurchaseOrderStatus.SENT && next == PurchaseOrderStatus.SHIPPED) {
            shipmentService.createForPurchase(po, activeSupplier(po));
            po.setShippedAt(now);
        } else if (next == PurchaseOrderStatus.CANCELLED && from != PurchaseOrderStatus.RECEIVED && from != PurchaseOrderStatus.CANCELLED) {
            shipmentService.cancelForPurchase(po); // Previously received stock remains physical stock.
            po.setCancelledAt(now);
        } else {
            throw ApiException.conflict("Invalid purchase order transition: " + from + " -> " + next);
        }
        po.setStatus(next);
    }

    private Supplier activeSupplier(PurchaseOrder po) {
        Supplier supplier = suppliers.findLockedById(po.getSupplierId()).orElseThrow(() -> ApiException.notFound("Supplier not found"));
        if (supplier.getStatus() != SupplierStatus.ACTIVE) throw ApiException.conflict("Supplier is inactive");
        return supplier;
    }

    private void receiveLocked(PurchaseOrder po, int cumulative) {
        int previous = po.getReceivedQuantity();
        if (cumulative < previous) throw ApiException.conflict("Cumulative receipt cannot decrease");
        if (cumulative > po.getQuantity()) throw ApiException.badRequest("Receipt exceeds ordered quantity");
        if (cumulative == previous) return; // Idempotent retry, including a completed order.
        if (po.getStatus() != PurchaseOrderStatus.SHIPPED && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED)
            throw ApiException.conflict("Purchase order must be shipped before receiving stock");

        List<Shipment> linked = shipments.findByPurchaseOrderIdOrderByIdAsc(po.getId());
        if (linked.size() > 1) throw ApiException.conflict("Multiple linked shipments require manual reconciliation");
        Shipment shipment = linked.isEmpty() ? null : linked.get(0);
        if (shipment != null && shipment.getStatus() == ShipmentStatus.DELIVERED)
            throw ApiException.conflict("Delivered shipment and purchase receipt disagree");
        if (cumulative == po.getQuantity() && shipment != null) {
            // The shipment delivery path performs the remaining credit and marks both records delivered.
            shipmentService.status(shipment.getId(), ShipmentStatus.DELIVERED);
            return;
        }
        stock.receive(po.getProductId(), cumulative - previous, shipment == null
                ? StockReference.purchase(po.getId(), po.getOrderNumber(), "Purchase order receipt")
                : StockReference.shipment(shipment, "Partial purchase receipt"));
        LocalDateTime now = UtcTime.now();
        po.setReceivedQuantity(cumulative);
        po.setLastReceivedAt(now);
        po.setStatus(cumulative == po.getQuantity() ? PurchaseOrderStatus.RECEIVED : PurchaseOrderStatus.PARTIALLY_RECEIVED);
        if (po.getStatus() == PurchaseOrderStatus.RECEIVED) po.setReceivedAt(now);
        supplierProducts.recordReceipt(po.getSupplierId(), po.getProductId());
    }
}
