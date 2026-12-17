package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.AnalyticsDtos.*;
import com.dundermufflin.backend.dto.ApiDtos.InventoryResponse;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AnalyticsService {
    private static final Set<CustomerOrderStatus> PENDING = EnumSet.of(CustomerOrderStatus.RECEIVED, CustomerOrderStatus.VERIFIED, CustomerOrderStatus.ON_HOLD);
    private static final Set<CustomerOrderStatus> ORDER_TERMINAL = EnumSet.of(CustomerOrderStatus.DELIVERED, CustomerOrderStatus.CANCELLED, CustomerOrderStatus.REJECTED);
    private static final Set<PurchaseOrderStatus> PO_TERMINAL = EnumSet.of(PurchaseOrderStatus.RECEIVED, PurchaseOrderStatus.CANCELLED);
    private final StockService stock;
    private final ShipmentRepository shipments;
    private final StockMovementRepository movements;
    private final CustomerOrderRepository orders;
    private final PurchaseOrderRepository purchaseOrders;
    private final DriverRepository drivers;
    private final VehicleRepository vehicles;

    public AnalyticsService(StockService stock, ShipmentRepository shipments, StockMovementRepository movements,
        CustomerOrderRepository orders, PurchaseOrderRepository purchaseOrders, DriverRepository drivers, VehicleRepository vehicles) {
        this.stock = stock; this.shipments = shipments; this.movements = movements; this.orders = orders;
        this.purchaseOrders = purchaseOrders; this.drivers = drivers; this.vehicles = vehicles;
    }

    public Dashboard dashboard() {
        return dashboardAt(Instant.now());
    }

    public List<InventoryForecast> inventory() {
        Instant now = Instant.now();
        return forecasts(now, shipments.findAll());
    }

    public InventoryForecast inventory(Long productId) {
        return inventory().stream().filter(p -> p.productId().equals(productId)).findFirst()
            .orElseThrow(() -> ApiException.notFound("Product not found: " + productId));
    }

    public List<OperationalAlert> alerts() {
        return dashboard().alerts();
    }

    // Does not serialize route history or perform per-shipment tracking queries.
    Dashboard dashboardAt(Instant now) {
        LocalDateTime timestamp = UtcTime.local(now);
        LocalDate today = timestamp.toLocalDate();
        List<Shipment> all = shipments.findAll();
        List<Shipment> active = all.stream().filter(s -> s.getStatus() != ShipmentStatus.DELIVERED).toList();
        List<Shipment> late = active.stream().filter(s -> delayed(s, timestamp)).toList();
        List<Shipment> delivered = all.stream().filter(s -> s.getStatus() == ShipmentStatus.DELIVERED).toList();
        List<CustomerOrder> orderRows = orders.findAll();
        List<PurchaseOrder> poRows = purchaseOrders.findAll();
        List<Driver> driverRows = drivers.findAll();
        List<Vehicle> vehicleRows = vehicles.findAll();
        List<InventoryResponse> raw = stock.list();
        List<InventoryForecast> items = forecasts(now, all, raw);
        // Separate the configured operational reorder threshold from forecast reorder points.
        long low = raw.stream().filter(p -> p.available() <= p.reorderLevel()).count();
        List<CustomerOrder> overdueOrders = orderRows.stream().filter(o -> !ORDER_TERMINAL.contains(o.getStatus())
            && o.getExpectedDeliveryAt() != null && o.getExpectedDeliveryAt().isBefore(timestamp)).toList();
        List<PurchaseOrder> overduePOs = poRows.stream().filter(p -> p.getStatus() != PurchaseOrderStatus.DRAFT
            && !PO_TERMINAL.contains(p.getStatus()) && p.getExpectedDate() != null && p.getExpectedDate().isBefore(today)).toList();
        long inbound = active.stream().filter(s -> s.getShipmentType() == ShipmentType.INBOUND).count();
        long outbound = active.stream().filter(s -> s.getShipmentType() == ShipmentType.OUTBOUND).count();
        long transfer = active.stream().filter(s -> s.getShipmentType() == ShipmentType.TRANSFER).count();
        long eligibleDrivers = driverRows.stream().filter(d -> d.getStatus() == DriverStatus.AVAILABLE
            && (d.getLicenceExpiry() == null || !d.getLicenceExpiry().isBefore(today))).count();
        long eligibleVehicles = vehicleRows.stream().filter(v -> v.getStatus() == VehicleStatus.AVAILABLE
            && (v.getMaintenanceDue() == null || v.getMaintenanceDue().isAfter(today))).count();
        Kpis kpis = new Kpis(orderRows.stream().filter(o -> PENDING.contains(o.getStatus())).count(), low,
            poRows.stream().filter(p -> !PO_TERMINAL.contains(p.getStatus())).count(), eligibleDrivers, eligibleVehicles,
            items.size(), items.stream().mapToLong(InventoryForecast::onHand).sum(),
            items.stream().mapToLong(InventoryForecast::available).sum(), items.stream().mapToLong(InventoryForecast::reserved).sum(),
            items.stream().filter(i -> i.risk() == Risk.CRITICAL || i.risk() == Risk.HIGH).count(),
            active.size(), inbound, outbound, late.size(), delivered.size(), overdueOrders.size(), overduePOs.size());
        List<Shipment> measured = delivered.stream().filter(s -> s.getExpectedDeliveryAt() != null && s.getDeliveredAt() != null).toList();
        long onTime = measured.stream().filter(s -> !s.getDeliveredAt().isAfter(s.getExpectedDeliveryAt())).count();
        DeliveryPerformance performance = new DeliveryPerformance(delivered.size(), measured.size(), onTime,
            measured.isEmpty() ? null : 100.0 * onTime / measured.size());

        List<OperationalAlert> alerts = new ArrayList<>();
        for (InventoryForecast item : items) {
            if (item.risk() == Risk.CRITICAL || item.risk() == Risk.HIGH)
                add(alerts, AlertType.STOCKOUT_RISK, item.risk() == Risk.CRITICAL ? Severity.CRITICAL : Severity.HIGH,
                    "PRODUCT", item.productId(), item.sku(), "Estimated stock shortage; review the restock recommendation.");
            if (item.uncertainIncoming() > 0)
                add(alerts, AlertType.INBOUND_ETA_UNCERTAIN, Severity.WARNING, "PRODUCT", item.productId(), item.sku(),
                    "Incoming stock has a missing, overdue or delayed ETA; not credited to the forecast.");
        }
        for (InventoryResponse p : raw) if (p.available() <= p.reorderLevel())
            add(alerts, AlertType.REORDER_LEVEL, Severity.HIGH, "PRODUCT", p.id(), p.sku(), "Available stock is at or below the configured reorder level.");
        for (Shipment s : late) add(alerts, AlertType.SHIPMENT_DELAYED, Severity.HIGH, "SHIPMENT", s.getId(), s.getTrackingNumber(), "Shipment is delayed or past its expected delivery time.");
        for (CustomerOrder o : overdueOrders) add(alerts, AlertType.ORDER_OVERDUE, Severity.HIGH, "ORDER", o.getId(), o.getOrderNumber(), "Customer order is past its expected delivery time.");
        for (PurchaseOrder p : overduePOs) add(alerts, AlertType.PURCHASE_ORDER_OVERDUE, Severity.HIGH, "PURCHASE_ORDER", p.getId(), p.getOrderNumber(), "Purchase order is past its expected arrival date.");
        for (Driver d : driverRows) if (d.getLicenceExpiry() != null && d.getLicenceExpiry().isBefore(today))
            add(alerts, AlertType.DRIVER_LICENCE_EXPIRED, Severity.HIGH, "DRIVER", d.getId(), null, "Driver licence has expired; check dispatch eligibility.");
        for (Vehicle v : vehicleRows) if (v.getMaintenanceDue() != null && !v.getMaintenanceDue().isAfter(today))
            add(alerts, AlertType.VEHICLE_MAINTENANCE_DUE, Severity.WARNING, "VEHICLE", v.getId(), null, "Vehicle maintenance is due; check dispatch eligibility.");
        alerts.sort(Comparator.comparing(OperationalAlert::severity).thenComparing(OperationalAlert::type).thenComparing(OperationalAlert::entityId));
        return new Dashboard(now, kpis, new ShipmentFlow(inbound, outbound, transfer, late.size(), delivered.size()),
            performance, items, List.copyOf(alerts));
    }

    private List<InventoryForecast> forecasts(Instant now, List<Shipment> all) {
        return forecasts(now, all, stock.list());
    }
    private List<InventoryForecast> forecasts(Instant now, List<Shipment> all, List<InventoryResponse> items) {
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        LocalDateTime timestamp = UtcTime.local(now);
        Set<Long> delayedIds = all.stream().filter(s -> delayed(s, timestamp)).map(Shipment::getId).collect(Collectors.toSet());
        Map<Long, Map<LocalDate, Long>> samples = new HashMap<>();
        if (items.stream().anyMatch(p -> p.dailyUse() == null || p.dailyUse() <= 0
            || !Double.isFinite(p.dailyUse()) || p.dailyUse() > Integer.MAX_VALUE)) {
            for (var sample : movements.findDispatchSamples(today.minusDays(InventoryForecastEngine.HISTORY_DAYS).atStartOfDay(), today.atStartOfDay())) {
                // DISPATCHED events store signed negative quantity. Count gross dispatches;
                // cancellation adjustments, reservations and receipts are not usage.
                if (sample.getQuantity() < 0) samples.computeIfAbsent(sample.getProductId(), k -> new HashMap<>())
                    .merge(sample.getCreatedAt().toLocalDate(), -(long) sample.getQuantity(), Long::sum);
            }
        }
        return items.stream().map(p -> InventoryForecastEngine.forecast(p,
                InventoryForecastEngine.demand(p.dailyUse(), samples.getOrDefault(p.id(), Map.of()), today), now, delayedIds))
            .sorted(Comparator.comparing(InventoryForecast::risk)
                .thenComparing(InventoryForecast::daysOfCover, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(InventoryForecast::productId)).toList();
    }

    private static boolean delayed(Shipment s, LocalDateTime now) {
        return s.getStatus() != ShipmentStatus.DELIVERED && (s.getStatus() == ShipmentStatus.DELAYED
            || (s.getExpectedDeliveryAt() != null && s.getExpectedDeliveryAt().isBefore(now)));
    }
    private static void add(List<OperationalAlert> alerts, AlertType type, Severity severity,
                            String entityType, Long id, String ref, String message) {
        alerts.add(new OperationalAlert(type.name() + ":" + id, type, severity, entityType, id, ref, message));
    }
}
