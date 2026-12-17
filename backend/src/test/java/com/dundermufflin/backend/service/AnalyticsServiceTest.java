package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.AnalyticsDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.repository.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnalyticsServiceTest {
    private final StockService stock = mock(StockService.class);
    private final ShipmentRepository shipments = mock(ShipmentRepository.class);
    private final StockMovementRepository movements = mock(StockMovementRepository.class);
    private final CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
    private final PurchaseOrderRepository pos = mock(PurchaseOrderRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final AnalyticsService service = new AnalyticsService(stock, shipments, movements, orders, pos, drivers, vehicles);
    private static final Instant NOW = InventoryForecastEngineTest.NOW;
    private static final LocalDateTime TIME = UtcTime.local(NOW);
    private static Shipment shipment(long id, ShipmentStatus status, ShipmentType type, LocalDateTime eta, LocalDateTime delivered) {
        Shipment s = new Shipment(); s.setId(id); s.setTrackingNumber("S"+id); s.setStatus(status);
        s.setShipmentType(type); s.setExpectedDeliveryAt(eta); s.setDeliveredAt(delivered); return s;
    }
    private static void setId(Object value, Long id) {
        try { var field = value.getClass().getDeclaredField("id"); field.setAccessible(true); field.set(value, id); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    @Test void dashboardCountsOverdueButExcludesDeliveredFromActiveAndUsesKnownEtaDenominator() {
        when(shipments.findAll()).thenReturn(List.of(
            shipment(1, ShipmentStatus.IN_TRANSIT, ShipmentType.INBOUND, TIME.minusHours(1), null),
            shipment(2, ShipmentStatus.DELIVERED, ShipmentType.OUTBOUND, TIME, TIME),
            shipment(3, ShipmentStatus.DELIVERED, ShipmentType.OUTBOUND, TIME, TIME.plusHours(1)),
            shipment(4, ShipmentStatus.DELIVERED, ShipmentType.OUTBOUND, null, TIME)));
        when(stock.list()).thenReturn(List.of(InventoryForecastEngineTest.item(100, 80, 10, 3, List.of(), 0)));
        CustomerOrder o = new CustomerOrder(); setId(o, 1L); o.setStatus(CustomerOrderStatus.RECEIVED); o.setExpectedDeliveryAt(TIME.minusHours(1));
        CustomerOrder cancelled = new CustomerOrder(); setId(cancelled, 2L); cancelled.setStatus(CustomerOrderStatus.CANCELLED); cancelled.setExpectedDeliveryAt(TIME.minusHours(1));
        when(orders.findAll()).thenReturn(List.of(o, cancelled));
        PurchaseOrder p = new PurchaseOrder(); setId(p, 1L); p.setStatus(PurchaseOrderStatus.SENT); p.setExpectedDate(TIME.toLocalDate().minusDays(1));
        PurchaseOrder draft = new PurchaseOrder(); setId(draft, 2L); draft.setStatus(PurchaseOrderStatus.DRAFT); draft.setExpectedDate(TIME.toLocalDate().minusDays(1));
        when(pos.findAll()).thenReturn(List.of(p, draft));
        Driver d = new Driver(); setId(d, 1L); d.setStatus(DriverStatus.AVAILABLE); d.setLicenceExpiry(TIME.toLocalDate().minusDays(1));
        when(drivers.findAll()).thenReturn(List.of(d));
        Vehicle v = new Vehicle(); setId(v, 1L); v.setStatus(VehicleStatus.AVAILABLE); v.setMaintenanceDue(TIME.toLocalDate());
        when(vehicles.findAll()).thenReturn(List.of(v));
        Dashboard result = service.dashboardAt(NOW);
        assertEquals(1, result.kpis().activeShipments());
        assertEquals(1, result.kpis().delayedShipments());
        assertEquals(3, result.kpis().deliveredShipments());
        assertEquals(1, result.kpis().pendingOrders());
        assertEquals(1, result.kpis().overdueOrders());
        assertEquals(2, result.kpis().openPurchaseOrders());
        assertEquals(1, result.kpis().overduePurchaseOrders());
        assertEquals(0, result.kpis().availableDrivers());
        assertEquals(0, result.kpis().availableVehicles());
        assertEquals(1, result.kpis().forecastStockoutRisk());
        assertEquals(20, result.kpis().unitsAvailable());
        assertEquals(2, result.deliveryPerformance().deliveredWithEta());
        assertEquals(50.0, result.deliveryPerformance().onTimeRatePercent());
        assertEquals(Severity.CRITICAL, result.alerts().get(0).severity());
        assertTrue(result.alerts().stream().anyMatch(a -> a.type() == AlertType.SHIPMENT_DELAYED && a.entityId() == 1));
        assertTrue(result.alerts().stream().anyMatch(a -> a.type() == AlertType.DRIVER_LICENCE_EXPIRED));
        verify(stock, times(1)).list();
        verifyNoInteractions(movements);
    }
    @Test void emptyDataHasNoAlertsAndUndefinedOnTimeRate() {
        Dashboard result = service.dashboardAt(NOW);
        assertEquals(0, result.kpis().productsTracked());
        assertNull(result.deliveryPerformance().onTimeRatePercent());
        assertTrue(result.alerts().isEmpty());
    }
    @Test void missingConfiguredUseReadsCompletedHistoryUsingSignedDispatches() {
        when(stock.list()).thenReturn(List.of(InventoryForecastEngineTest.item(100, 0, 0, 3, List.of(), 0)));
        List<StockMovementRepository.DispatchSample> records = new ArrayList<>();
        for (int day=1; day<=3; day++) {
            var row = mock(StockMovementRepository.DispatchSample.class);
            when(row.getProductId()).thenReturn(1L);
            when(row.getCreatedAt()).thenReturn(TIME.minusDays(day));
            when(row.getQuantity()).thenReturn(-28);
            records.add(row);
        }
        when(movements.findDispatchSamples(TIME.toLocalDate().minusDays(7).atStartOfDay(), TIME.toLocalDate().atStartOfDay())).thenReturn(records);
        var f = service.dashboardAt(NOW).inventory().get(0);
        assertEquals(DemandSource.DISPATCH_HISTORY, f.demandSource());
        assertEquals(18.0, f.dailyUse());
    }
}
