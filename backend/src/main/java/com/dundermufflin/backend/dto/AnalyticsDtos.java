package com.dundermufflin.backend.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}
    public enum Risk { CRITICAL, HIGH, OK, NO_DATA }
    public enum DemandSource { CONFIGURED, DISPATCH_HISTORY, NO_DATA }
    public enum AlertType { STOCKOUT_RISK, REORDER_LEVEL, SHIPMENT_DELAYED, INBOUND_ETA_UNCERTAIN, ORDER_OVERDUE, PURCHASE_ORDER_OVERDUE, DRIVER_LICENCE_EXPIRED, VEHICLE_MAINTENANCE_DUE }
    public enum Severity { CRITICAL, HIGH, WARNING }
    public record ProjectionPoint(int day, LocalDate date, long stock) {}
    public record RestockAdvice(int quantity, boolean expedite, int etaDays, Integer lateByDays) {}
    public record InventoryForecast(Long productId, String sku, String name, String unit, int onHand, int reserved,
        int available, double dailyUse, DemandSource demandSource, int leadTimeDays, long incoming,
        long scheduledIncoming, long uncertainIncoming, long reorderPoint, Double daysOfCover,
        Integer stockoutDay, LocalDate stockoutDate, Risk risk, List<ProjectionPoint> projection, RestockAdvice recommendation) {}
    public record OperationalAlert(String id, AlertType type, Severity severity, String entityType,
        Long entityId, String reference, String message) {}
    public record Kpis(long pendingOrders, long lowStockProducts, long openPurchaseOrders,
        long availableDrivers, long availableVehicles, long productsTracked, long unitsOnHand,
        long unitsAvailable, long unitsReserved, long forecastStockoutRisk, long activeShipments,
        long inboundShipments, long outboundShipments, long delayedShipments, long deliveredShipments,
        long overdueOrders, long overduePurchaseOrders) {}
    public record ShipmentFlow(long inbound, long outbound, long transfer, long delayed, long delivered) {}
    public record DeliveryPerformance(long delivered, long deliveredWithEta, long deliveredOnTime,
        Double onTimeRatePercent) {}
    public record Dashboard(Instant generatedAt, Kpis kpis, ShipmentFlow shipmentFlow,
        DeliveryPerformance deliveryPerformance, List<InventoryForecast> inventory, List<OperationalAlert> alerts) {}
}
