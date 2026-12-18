package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.repository.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.dto.ApiDtos.*;
import org.junit.jupiter.api.*;
import java.util.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShipmentServiceTest {
    private ShipmentRepository shipments;
    private ShipmentTrackingRepository tracking;
    private CatalogService catalog;
    private StockService stock;
    private ShipmentService service;
    private Shipment inbound;
    private CustomerOrderRepository orders;
    private PurchaseOrderRepository purchaseOrders;
    private ShipmentStatusHistoryRepository statusHistory;
    private FleetService fleet;

    @BeforeEach
    void setup() {
        shipments=mock(ShipmentRepository.class);
        tracking=mock(ShipmentTrackingRepository.class);
        catalog=mock(CatalogService.class);
        stock=mock(StockService.class);
        orders=mock(CustomerOrderRepository.class);
        purchaseOrders=mock(PurchaseOrderRepository.class);
        statusHistory=mock(ShipmentStatusHistoryRepository.class);
        fleet=mock(FleetService.class);
        service=new ShipmentService(shipments,tracking,mock(LocationRepository.class),mock(ProductRepository.class),
            catalog,stock,orders,purchaseOrders,statusHistory,fleet,mock(SupplierProductRepository.class),false,"Warehouse","Supplier","PAP-A4-001",1);
        inbound=new Shipment();
        inbound.setId(1L); inbound.setTrackingNumber("DM-TEST"); inbound.setShipmentType(ShipmentType.INBOUND);
        inbound.setProductId(2L); inbound.setSourceId(3L); inbound.setDestinationId(4L); inbound.setQuantity(25);
        inbound.setStatus(ShipmentStatus.IN_TRANSIT); inbound.setCurrentLatitude(12.0); inbound.setCurrentLongitude(77.0);
        inbound.setCreatedAt(UtcTime.now()); inbound.setUpdatedAt(UtcTime.now());
        ShipmentRepository.ShipmentLinks links=mock(ShipmentRepository.ShipmentLinks.class);
        when(links.getId()).thenReturn(1L);
        when(links.getOrderId()).thenReturn(null);
        when(links.getPurchaseOrderId()).thenReturn(null);
        when(shipments.findLinksById(1L)).thenReturn(Optional.of(links));
        when(shipments.findLockedById(1L)).thenReturn(Optional.of(inbound));
        Location source=new Location(); source.setId(3L); source.setName("Supplier"); source.setLatitude(12.0); source.setLongitude(77.0);
        Location dest=new Location(); dest.setId(4L); dest.setName("Warehouse"); dest.setLatitude(13.0); dest.setLongitude(78.0);
        Product product=new Product(); product.setId(2L); product.setName("Paper");
        when(catalog.requireLocation(3L)).thenReturn(source);
        when(catalog.requireLocation(4L)).thenReturn(dest);
        when(catalog.requireProduct(2L)).thenReturn(product);
        List<ShipmentTracking> events=new ArrayList<>();
        when(tracking.findByShipmentIdOrderByRecordedAtAscIdAsc(1L)).thenAnswer(invocation -> List.copyOf(events));
        when(tracking.saveAndFlush(any(ShipmentTracking.class))).thenAnswer(invocation -> {
            ShipmentTracking event=invocation.getArgument(0);
            events.add(event);
            return event;
        });
    }

    @Test void receiveInboundOnlyOnce() {
        assertEquals(ShipmentStatus.DELIVERED,service.status(1L,ShipmentStatus.DELIVERED).status());
        assertEquals(ShipmentStatus.DELIVERED,service.status(1L,ShipmentStatus.DELIVERED).status());
        verify(stock,times(1)).receive(eq(2L),eq(25),any(StockReference.class));
        verify(tracking,times(1)).saveAndFlush(any(ShipmentTracking.class));
    }

    @Test void deliverySnapsToDestinationAndRecordsTerminalHistory() {
        inbound.setShipmentType(ShipmentType.OUTBOUND);
        var result=service.status(1L,ShipmentStatus.DELIVERED);
        assertEquals(13.0,result.lat(),0.00001);
        assertEquals(78.0,result.lng(),0.00001);
        assertEquals(List.of(List.of(13.0,78.0)),result.path());
        var event=org.mockito.ArgumentCaptor.forClass(ShipmentTracking.class);
        verify(tracking).saveAndFlush(event.capture());
        assertEquals(ShipmentStatus.DELIVERED,event.getValue().getStatus());
        assertEquals(13.0,event.getValue().getLatitude(),0.00001);
        assertEquals(78.0,event.getValue().getLongitude(),0.00001);
        verifyNoInteractions(stock);
        assertThrows(ApiException.class,()->service.updateLocation(1L,new LocationUpdate(12.4,77.4)));
    }

    @Test void demoArrivalRecordsOneFinalEventAndStops() {
        service=new ShipmentService(shipments,tracking,mock(LocationRepository.class),mock(ProductRepository.class),
            catalog,stock,orders,purchaseOrders,statusHistory,fleet,mock(SupplierProductRepository.class),true,"Warehouse","Supplier","PAP-A4-001",1);
        inbound.setTrackingNumber("DEMO-TEST");
        inbound.setCurrentLatitude(12.95); inbound.setCurrentLongitude(77.95);
        var arrived=service.simulateStep(1L);
        assertEquals(ShipmentStatus.DELIVERED,arrived.status());
        assertEquals(13.0,arrived.lat(),0.00001);
        assertEquals(78.0,arrived.lng(),0.00001);
        assertEquals(List.of(List.of(13.0,78.0)),arrived.path());
        assertEquals(arrived,service.simulateStep(1L));
        verify(tracking,times(1)).saveAndFlush(any(ShipmentTracking.class));
        verify(stock,times(1)).receive(eq(2L),eq(25),any(StockReference.class));
    }

    @Test void reconfirmOldDeliveryDoesNotReceiveStockAgain() {
        inbound.setStatus(ShipmentStatus.DELIVERED);
        inbound.setDeliveredAt(UtcTime.now().minusDays(1));
        var originalTime=inbound.getDeliveredAt();
        var repaired=service.status(1L,ShipmentStatus.DELIVERED);
        assertEquals(13.0,repaired.lat(),0.00001);
        assertEquals(78.0,repaired.lng(),0.00001);
        assertEquals(originalTime,inbound.getDeliveredAt());
        service.status(1L,ShipmentStatus.DELIVERED);
        verify(tracking,times(1)).saveAndFlush(any(ShipmentTracking.class));
        verifyNoInteractions(stock);
    }

    @Test void cantReopenDelivered() {
        service.status(1L,ShipmentStatus.DELIVERED);
        assertThrows(ApiException.class,()->service.status(1L,ShipmentStatus.IN_TRANSIT));
    }

    @Test void updatesCoordinatesAndHistory() {
        var updated=service.updateLocation(1L,new LocationUpdate(12.4,77.4));
        assertEquals(12.4,updated.lat(),0.00001);
        assertEquals(77.4,updated.lng(),0.00001);
        verify(tracking).saveAndFlush(any(ShipmentTracking.class));
    }

    @Test void refusesIncompleteRealShipment() {
        assertThrows(ApiException.class,()-> service.create(new CreateShipmentRequest(null,null,null,null,null,null,"HQ","Mysuru")));
    }

    @Test void rejectsDemoInRealMode() {
        assertThrows(ApiException.class,()->service.simulateStep(1L));
    }

    @Test void storesSuppliedTelemetryWithoutInventingMissingValues() {
        var response=service.updateLocation(1L,new LocationUpdate(12.4,77.4,new BigDecimal("34.5"),
                new BigDecimal("90"),new BigDecimal("10"),"GPS sample"));
        assertEquals(new BigDecimal("34.500"),response.speedKmh());
        assertEquals(new BigDecimal("90.000"),response.heading());
        assertEquals("GPS sample",response.note());
        var event=org.mockito.ArgumentCaptor.forClass(ShipmentTracking.class);
        verify(tracking).saveAndFlush(event.capture());
        assertEquals("MANUAL_GPS",event.getValue().getLocationSource());
        assertThrows(ApiException.class,()->service.updateLocation(1L,new LocationUpdate(12.4,77.4,null,new BigDecimal("360"),null,null)));
    }
}
