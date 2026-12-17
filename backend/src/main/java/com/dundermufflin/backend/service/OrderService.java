package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class OrderService {
    private final CustomerOrderRepository orders;
    private final CustomerRepository customers;
    private final ShipmentRepository shipments;
    private final CatalogService catalog;
    private final StockService stock;
    private final ShipmentService shipmentService;

    public OrderService(CustomerOrderRepository orders, CustomerRepository customers,
                        ShipmentRepository shipments, CatalogService catalog,
                        StockService stock, ShipmentService shipmentService) {
        this.orders = orders; this.customers = customers; this.shipments = shipments;
        this.catalog = catalog; this.stock = stock; this.shipmentService = shipmentService;
    }

    public record Command(String number, Long customerId, Long productId, Integer quantity,
                          LocalDate date, CustomerOrderStatus status, OrderPriority priority,
                          BigDecimal unitPrice, LocalDateTime expectedDeliveryAt, String notes,
                          String cancellationReason) {}

    public List<CustomerOrder> list() { return orders.findAllByOrderByIdDesc(); }
    public CustomerOrder get(Long id) {
        return orders.findById(id).orElseThrow(() -> ApiException.notFound("Order not found: " + id));
    }
    private CustomerOrder lock(Long id) {
        return orders.findLockedById(id).orElseThrow(() -> ApiException.notFound("Order not found: " + id));
    }

    @Transactional
    public CustomerOrder create(Command r) {
        CustomerOrder order = new CustomerOrder();
        apply(order, r, true);
        CustomerOrderStatus status = r.status() == null ? CustomerOrderStatus.RECEIVED : r.status();
        if (!List.of(CustomerOrderStatus.RECEIVED, CustomerOrderStatus.ON_HOLD, CustomerOrderStatus.REJECTED).contains(status))
            throw ApiException.conflict("New orders must start Received, On hold or Rejected");
        order.setStatus(status);
        return orders.saveAndFlush(order);
    }

    @Transactional
    public CustomerOrder update(Long id, Command r) {
        CustomerOrder order = lock(id);
        apply(order, r, false);
        if (r.status() != null) transition(order, r.status());
        return orders.saveAndFlush(order);
    }

    @Transactional
    public CustomerOrder setStatus(Long id, CustomerOrderStatus status) {
        if (status == null) throw ApiException.badRequest("Status is required");
        CustomerOrder order = lock(id);
        transition(order, status);
        return orders.saveAndFlush(order);
    }

    @Transactional
    public void delete(Long id) {
        CustomerOrder order = lock(id);
        if (!editable(order.getStatus()))
            throw ApiException.conflict("Only orders without stock commitments can be deleted");
        orders.delete(order); orders.flush();
    }

    private void apply(CustomerOrder o, Command r, boolean create) {
        String number = create || r.number() != null ? ServiceChecks.required(r.number(), "Order number", 60)
                .toUpperCase(Locale.ROOT) : o.getOrderNumber();
        Long customerId = create || r.customerId() != null ? r.customerId() : o.getCustomerId();
        Long productId = create || r.productId() != null ? r.productId() : o.getProductId();
        Integer qty = create || r.quantity() != null ? r.quantity() : o.getQuantity();
        ServiceChecks.positive(qty, "Quantity");
        if (customerId == null || productId == null) throw ApiException.badRequest("Customer and product are required");

        if (!create && !editable(o.getStatus())
                && (!Objects.equals(number, o.getOrderNumber()) || !Objects.equals(customerId, o.getCustomerId())
                || !Objects.equals(productId, o.getProductId()) || !Objects.equals(qty, o.getQuantity())
                || (r.date() != null && !r.date().equals(o.getOrderDate()))
                || (r.unitPrice() != null && (o.getUnitPrice() == null || r.unitPrice().compareTo(o.getUnitPrice()) != 0))))
            throw ApiException.conflict("Confirmed order identity, product, price and quantity cannot change");

        if (create || !Objects.equals(number, o.getOrderNumber())) {
            boolean duplicate = create ? orders.findByOrderNumberIgnoreCase(number).isPresent()
                    : orders.existsByOrderNumberIgnoreCaseAndIdNot(number, o.getId());
            if (duplicate) throw ApiException.conflict("Order number already exists");
            o.setOrderNumber(number);
        }

        if (create || !Objects.equals(customerId, o.getCustomerId())) {
            Customer c = customers.findById(customerId).orElseThrow(() -> ApiException.notFound("Customer not found: " + customerId));
            if (c.getStatus() == CustomerStatus.INACTIVE) throw ApiException.conflict("Customer is inactive");
            o.setCustomerId(customerId);
        }
        if (create || !Objects.equals(productId, o.getProductId())) {
            Product p = catalog.requireProduct(productId);
            if (!Boolean.TRUE.equals(p.getActive())) throw ApiException.conflict("Product is inactive");
            o.setProductId(productId);
            if (r.unitPrice() == null) o.setUnitPrice(p.getUnitPrice());
        }
        o.setQuantity(qty);
        if (r.date() != null) o.setOrderDate(r.date());
        if (r.priority() != null) o.setPriority(r.priority());
        if (r.unitPrice() != null) o.setUnitPrice(ServiceChecks.decimal(r.unitPrice(), "Unit price", 14, 2, false));
        if (r.expectedDeliveryAt() != null) {
            if (!create && (o.getStatus() == CustomerOrderStatus.DISPATCHED || o.getStatus() == CustomerOrderStatus.DELIVERED)
                    && !r.expectedDeliveryAt().equals(o.getExpectedDeliveryAt()))
                throw ApiException.conflict("Expected delivery cannot change after dispatch");
            o.setExpectedDeliveryAt(r.expectedDeliveryAt());
        }
        if (r.notes() != null) o.setNotes(ServiceChecks.optional(r.notes(), "Notes", 2000));
        if (r.cancellationReason() != null) o.setCancellationReason(ServiceChecks.optional(r.cancellationReason(), "Reason", 1000));
    }

    private void transition(CustomerOrder o, CustomerOrderStatus next) {
        CustomerOrderStatus previous = o.getStatus();
        if (previous == next) return;
        if (!allowed(previous, next))
            throw ApiException.conflict("Invalid order transition: " + previous + " -> " + next);

        LocalDateTime now = UtcTime.now();
        if (next == CustomerOrderStatus.CONFIRMED) {
            Customer c = customers.findLockedById(o.getCustomerId())
                    .orElseThrow(() -> ApiException.notFound("Customer not found"));
            if (c.getStatus() != CustomerStatus.ACTIVE) throw ApiException.conflict("Customer is not active");
            Product p = catalog.lockProduct(o.getProductId());
            if (!Boolean.TRUE.equals(p.getActive())) throw ApiException.conflict("Product is inactive");
            stock.reserve(o.getProductId(), o.getQuantity(), StockReference.order(o.getId(), o.getOrderNumber(), "Order confirmed"));
            o.setConfirmedAt(now);
        } else if (next == CustomerOrderStatus.DISPATCHED) {
            Customer c = customers.findLockedById(o.getCustomerId())
                    .orElseThrow(() -> ApiException.notFound("Customer not found"));
            if (c.getStatus() != CustomerStatus.ACTIVE) throw ApiException.conflict("Customer is not active");
            shipmentService.createForOrder(o, c); // This consumes the reservation and records dispatch once.
            o.setDispatchedAt(now);
        } else if (next == CustomerOrderStatus.DELIVERED) {
            List<Shipment> linked = shipments.findByOrderIdOrderByIdAsc(o.getId());
            if (linked.size() != 1) throw ApiException.conflict("Order must have one linked shipment");
            shipmentService.status(linked.get(0).getId(), ShipmentStatus.DELIVERED);
            if (o.getDeliveredAt() == null) o.setDeliveredAt(now);
        } else if (next == CustomerOrderStatus.CANCELLED || next == CustomerOrderStatus.REJECTED) {
            if (reserved(previous)) stock.release(o.getProductId(), o.getQuantity(),
                    StockReference.order(o.getId(), o.getOrderNumber(), "Order " + next.name().toLowerCase(Locale.ROOT)));
            o.setCancelledAt(now);
        }
        o.setStatus(next);
    }

    private static boolean editable(CustomerOrderStatus status) {
        return status == CustomerOrderStatus.RECEIVED || status == CustomerOrderStatus.VERIFIED || status == CustomerOrderStatus.ON_HOLD;
    }

    private static boolean reserved(CustomerOrderStatus status) {
        return status == CustomerOrderStatus.CONFIRMED || status == CustomerOrderStatus.PROCESSING || status == CustomerOrderStatus.PACKED;
    }

    private static boolean allowed(CustomerOrderStatus from, CustomerOrderStatus to) {
        if ((editable(from) || reserved(from)) && (to == CustomerOrderStatus.CANCELLED || to == CustomerOrderStatus.REJECTED))
            return true;
        return switch (from) {
            case RECEIVED -> to == CustomerOrderStatus.VERIFIED || to == CustomerOrderStatus.ON_HOLD;
            case ON_HOLD -> to == CustomerOrderStatus.RECEIVED || to == CustomerOrderStatus.VERIFIED;
            case VERIFIED -> to == CustomerOrderStatus.CONFIRMED || to == CustomerOrderStatus.ON_HOLD;
            case CONFIRMED -> to == CustomerOrderStatus.PROCESSING;
            case PROCESSING -> to == CustomerOrderStatus.PACKED;
            case PACKED -> to == CustomerOrderStatus.DISPATCHED;
            case DISPATCHED -> to == CustomerOrderStatus.DELIVERED;
            default -> false;
        };
    }
}
