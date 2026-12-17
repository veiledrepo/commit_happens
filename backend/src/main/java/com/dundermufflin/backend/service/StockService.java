package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StockService {
    private static final List<PurchaseOrderStatus> OPEN_PO = List.of(
            PurchaseOrderStatus.SENT, PurchaseOrderStatus.SHIPPED, PurchaseOrderStatus.PARTIALLY_RECEIVED);
    private final InventoryRepository inventory;
    private final ProductRepository products;
    private final ShipmentRepository shipments;
    private final CatalogService catalog;
    private final StockMovementRepository movements;
    private final PurchaseOrderRepository purchaseOrders;

    public StockService(InventoryRepository inventory, ProductRepository products, ShipmentRepository shipments,
                        CatalogService catalog, StockMovementRepository movements, PurchaseOrderRepository purchaseOrders) {
        this.inventory = inventory; this.products = products; this.shipments = shipments;
        this.catalog = catalog; this.movements = movements; this.purchaseOrders = purchaseOrders;
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> list() {
        Map<Long, Inventory> rows = inventory.findAll().stream()
                .collect(Collectors.toMap(Inventory::getProductId, x -> x));
        Map<Long, List<Arrival>> arrivals = arrivals().stream().collect(Collectors.groupingBy(Arrival::productId));
        LocalDateTime now = UtcTime.now();
        return products.findAll().stream().sorted(Comparator.comparing(Product::getId))
                .map(p -> dto(p, rows.getOrDefault(p.getId(), CatalogService.emptyInventory(p.getId())),
                        arrivals.getOrDefault(p.getId(), List.of()), now)).toList();
    }

    @Transactional(readOnly = true)
    public InventoryResponse get(Long id) {
        Product p = catalog.requireProduct(id);
        return dto(p, inventory.findById(id).orElseGet(() -> CatalogService.emptyInventory(id)),
                arrivals().stream().filter(a -> a.productId().equals(id)).toList(), UtcTime.now());
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> incomingByProduct() {
        return arrivals().stream().collect(Collectors.groupingBy(Arrival::productId, Collectors.summingLong(Arrival::quantity)));
    }

    @Transactional
    public InventoryResponse upsert(Long productId, InventoryRequest request) {
        ServiceChecks.nonNegative(request.onHand(), "On hand");
        ServiceChecks.nonNegative(request.leadTimeDays(), "Lead time");
        if (request.dailyUse() == null || !Double.isFinite(request.dailyUse()) || request.dailyUse() < 0)
            throw ApiException.badRequest("Daily usage must be finite and non-negative");
        Inventory row = lockOrCreate(productId);
        int delta = request.onHand() - row.getOnHand();
        if (delta != 0) apply(row, StockMovementType.ADJUSTMENT, delta, delta, 0,
                StockReference.adjustment("Inventory adjustment"));
        row.setDailyUse(request.dailyUse());
        row.setLeadTimeDays(request.leadTimeDays());
        row.setUpdatedAt(UtcTime.now());
        inventory.saveAndFlush(row);
        return get(productId);
    }

    // Product is the lock owner, even when no inventory row yet exists.
    // All callers making changes must already be in a write transaction.
    Inventory lockOrCreate(Long productId) {
        catalog.lockProduct(productId);
        return inventory.findById(productId).orElseGet(() -> inventory.saveAndFlush(CatalogService.emptyInventory(productId)));
    }

    @Transactional
    public StockMovement adjustStock(Long productId, int delta, String reason) {
        if (delta == 0) throw ApiException.badRequest("Adjustment cannot be zero");
        return apply(lockOrCreate(productId), StockMovementType.ADJUSTMENT, delta, delta, 0,
                StockReference.adjustment(ServiceChecks.required(reason, "Reason", 1000)));
    }

    void adjust(Long productId, int delta) {
        if (delta != 0) apply(lockOrCreate(productId), StockMovementType.ADJUSTMENT, delta, delta, 0,
                StockReference.adjustment("Inventory adjustment"));
    }

    void reserve(Long productId, int qty, StockReference ref) {
        ServiceChecks.positive(qty, "Quantity");
        apply(lockOrCreate(productId), StockMovementType.RESERVED, qty, 0, qty, ref);
    }

    void release(Long productId, int qty, StockReference ref) {
        ServiceChecks.positive(qty, "Quantity");
        apply(lockOrCreate(productId), StockMovementType.RELEASED, -qty, 0, -qty, ref);
    }

    void dispatch(Long productId, int qty, boolean reserved, StockReference ref) {
        ServiceChecks.positive(qty, "Quantity");
        apply(lockOrCreate(productId), StockMovementType.DISPATCHED, -qty, -qty, reserved ? -qty : 0, ref);
    }

    void receive(Long productId, int qty, StockReference ref) {
        ServiceChecks.positive(qty, "Quantity");
        apply(lockOrCreate(productId), StockMovementType.RECEIVED, qty, qty, 0, ref);
    }

    void returnDirectShipment(Shipment shipment) {
        apply(lockOrCreate(shipment.getProductId()), StockMovementType.ADJUSTMENT,
                shipment.getQuantity(), shipment.getQuantity(), 0,
                StockReference.shipment(shipment, "Cancelled outbound shipment"));
    }

    private StockMovement apply(Inventory row, StockMovementType type, int quantity,
                                int onHandDelta, int reservedDelta, StockReference ref) {
        long onHand = (long) row.getOnHand() + onHandDelta;
        long reserved = (long) row.getReservedQuantity() + reservedDelta;
        if (onHand < 0 || reserved > onHand)
            throw ApiException.conflict("Insufficient stock for product " + row.getProductId());
        if (reserved < 0) throw ApiException.conflict("Insufficient reserved stock for product " + row.getProductId());
        if (onHand > Integer.MAX_VALUE || reserved > Integer.MAX_VALUE)
            throw ApiException.conflict("Inventory quantity exceeds supported range");

        row.setOnHand((int) onHand);
        row.setReservedQuantity((int) reserved);
        row.setUpdatedAt(UtcTime.now());
        inventory.save(row);

        StockMovement event = new StockMovement();
        event.setProductId(row.getProductId());
        event.setType(type);
        event.setQuantity(quantity);
        event.setOnHandDelta(onHandDelta);
        event.setReservedDelta(reservedDelta);
        event.setOnHandAfter(row.getOnHand());
        event.setReservedAfter(row.getReservedQuantity());
        event.setOrderId(ref.orderId());
        event.setPurchaseOrderId(ref.purchaseOrderId());
        event.setShipmentId(ref.shipmentId());
        event.setReferenceNumber(ref.referenceNumber());
        event.setReason(ref.reason());
        return movements.save(event);
    }

    int leadTime(Long productId) {
        return inventory.findById(productId).map(Inventory::getLeadTimeDays).orElse(5);
    }

    private record Arrival(Long productId, Long shipmentId, int quantity, LocalDateTime eta) {}

    private List<Arrival> arrivals() {
        List<Shipment> open = shipments.findByShipmentTypeAndStatusNot(ShipmentType.INBOUND, ShipmentStatus.DELIVERED);
        Map<Long, Shipment> linked = new HashMap<>();
        List<Arrival> result = new ArrayList<>();
        for (Shipment s : open) {
            if (s.getPurchaseOrderId() == null) {
                result.add(new Arrival(s.getProductId(), s.getId(), s.getQuantity(), s.getExpectedDeliveryAt()));
            } else linked.putIfAbsent(s.getPurchaseOrderId(), s);
        }
        for (PurchaseOrder po : purchaseOrders.findByStatusIn(OPEN_PO)) {
            int remaining = po.getQuantity() - po.getReceivedQuantity();
            if (remaining <= 0) continue;
            Shipment s = linked.get(po.getId());
            LocalDateTime eta = s != null && s.getExpectedDeliveryAt() != null ? s.getExpectedDeliveryAt()
                    : po.getExpectedDate() == null ? null : po.getExpectedDate().atTime(23, 59, 59); // date-only ETA is due by end of UTC date
            result.add(new Arrival(po.getProductId(), s == null ? null : s.getId(), remaining, eta));
        }
        return result;
    }

    private static InventoryResponse dto(Product p, Inventory i, List<Arrival> inbound, LocalDateTime now) {
        List<InboundResponse> arrivals = inbound.stream().filter(a -> a.eta() != null)
                .sorted(Comparator.comparing(Arrival::eta))
                .map(a -> new InboundResponse(a.shipmentId(), a.quantity(), UtcTime.etaDays(a.eta(), now),
                        UtcTime.instant(a.eta()))).toList();
        return new InventoryResponse(p.getId(), p.getSku(), p.getName(), p.getUnit() == null ? "units" : p.getUnit(),
                i.getOnHand(), i.getDailyUse(), i.getLeadTimeDays(), arrivals, UtcTime.instant(i.getUpdatedAt()),i.getAvailableQuantity(),
                i.getReservedQuantity(),inbound.stream().mapToLong(Arrival::quantity).sum(),
                i.getReorderLevel(),i.getSafetyStock(),i.getStorageLocation());
    }
}
