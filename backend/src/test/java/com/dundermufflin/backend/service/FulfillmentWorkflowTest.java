package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FulfillmentWorkflowTest {
    private Inventory inventory;
    private Product product;
    private Customer customer;
    private Supplier supplier;
    private Driver driver;
    private Vehicle vehicle;
    private CustomerOrder order;
    private PurchaseOrder po;
    private StockService stock;
    private ShipmentService tracker;
    private OrderService sales;
    private PurchaseOrderService procurement;
    private FleetService fleet;
    private ShipmentRepository shipments;
    private CustomerOrderRepository orderRepo;
    private PurchaseOrderRepository poRepo;
    private StockMovementRepository movements;
    private ShipmentStatusHistoryRepository statuses;
    private final Map<Long,Shipment> shipmentRows = new LinkedHashMap<>();
    private final List<StockMovement> ledger = new ArrayList<>();
    private final List<ShipmentStatusHistory> history = new ArrayList<>();
    private final List<ShipmentTracking> gps = new ArrayList<>();

    @BeforeEach
    void setup() throws Exception {
        shipments = mock(ShipmentRepository.class);
        ShipmentTrackingRepository tracking = mock(ShipmentTrackingRepository.class);
        LocationRepository locations = mock(LocationRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        InventoryRepository inventories = mock(InventoryRepository.class);
        CatalogService catalog = mock(CatalogService.class);
        orderRepo = mock(CustomerOrderRepository.class);
        poRepo = mock(PurchaseOrderRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);
        SupplierRepository suppliers = mock(SupplierRepository.class);
        DriverRepository drivers = mock(DriverRepository.class);
        VehicleRepository vehicles = mock(VehicleRepository.class);
        movements = mock(StockMovementRepository.class);
        statuses = mock(ShipmentStatusHistoryRepository.class);

        product = new Product(); product.setId(1L); product.setName("Paper"); product.setUnit("ream"); product.setSku("PAP");
        product.setUnitWeightKg(new BigDecimal("2"));
        inventory = CatalogService.emptyInventory(1L); inventory.setOnHand(100);
        when(inventories.findById(1L)).thenReturn(Optional.of(inventory));
        when(inventories.findAll()).thenReturn(List.of(inventory));
        when(inventories.save(any(Inventory.class))).thenAnswer(i -> i.getArgument(0));
        when(inventories.saveAndFlush(any(Inventory.class))).thenAnswer(i -> i.getArgument(0));
        when(products.findAll()).thenReturn(List.of(product));
        when(catalog.requireProduct(1L)).thenReturn(product);
        when(catalog.lockProduct(1L)).thenReturn(product);

        Location warehouse=location(1L,"Warehouse","WAREHOUSE",12,77);
        Location customerLocation=location(2L,"Customer","CUSTOMER",13,78);
        Location supplierLocation=location(3L,"Supplier","SUPPLIER",14,79);
        when(locations.findFirstByNameIgnoreCaseOrderByIdAsc("Warehouse")).thenReturn(Optional.of(warehouse));
        when(locations.findFirstByNameIgnoreCaseOrderByIdAsc("Supplier")).thenReturn(Optional.of(supplierLocation));
        when(catalog.requireLocation(1L)).thenReturn(warehouse);
        when(catalog.requireLocation(2L)).thenReturn(customerLocation);
        when(catalog.requireLocation(3L)).thenReturn(supplierLocation);

        customer = new Customer(); setId(customer,1L); customer.setName("Test customer"); customer.setLocationId(2L);
        supplier = new Supplier(); setId(supplier,1L); supplier.setName("Test supplier"); supplier.setLocationId(3L);
        driver = new Driver(); setId(driver,1L); driver.setName("Driver");
        vehicle = new Vehicle(); setId(vehicle,1L); vehicle.setRegistrationNumber("TEST-1"); vehicle.setCapacityKg(new BigDecimal("1000"));
        when(customers.findById(1L)).thenReturn(Optional.of(customer));
        when(customers.findLockedById(1L)).thenReturn(Optional.of(customer));
        when(suppliers.findById(1L)).thenReturn(Optional.of(supplier));
        when(suppliers.findLockedById(1L)).thenReturn(Optional.of(supplier));
        when(drivers.findLockedById(1L)).thenReturn(Optional.of(driver));
        when(vehicles.findLockedById(1L)).thenReturn(Optional.of(vehicle));

        order = new CustomerOrder(); setId(order,10L); order.setOrderNumber("SO-10"); order.setCustomerId(1L);
        order.setProductId(1L); order.setQuantity(30);
        po = new PurchaseOrder(); setId(po,20L); po.setOrderNumber("PO-20"); po.setSupplierId(1L);
        po.setProductId(1L); po.setQuantity(50); po.setExpectedDate(LocalDate.now().plusDays(3));
        when(orderRepo.findLockedById(10L)).thenReturn(Optional.of(order));
        when(orderRepo.saveAndFlush(any(CustomerOrder.class))).thenAnswer(i -> i.getArgument(0));
        when(poRepo.findLockedById(20L)).thenReturn(Optional.of(po));
        when(poRepo.saveAndFlush(any(PurchaseOrder.class))).thenAnswer(i -> i.getArgument(0));
        when(poRepo.findByStatusIn(anyCollection())).thenAnswer(i ->
                ((Collection<?>)i.getArgument(0)).contains(po.getStatus()) ? List.of(po) : List.of());

        when(shipments.saveAndFlush(any(Shipment.class))).thenAnswer(i -> {
            Shipment s=i.getArgument(0);
            if (s.getId()==null) s.setId((long)shipmentRows.size()+1);
            shipmentRows.put(s.getId(),s); return s;
        });
        when(shipments.findLockedById(anyLong())).thenAnswer(i -> Optional.ofNullable(shipmentRows.get((Long)i.getArgument(0))));
        when(shipments.findLinksById(anyLong())).thenAnswer(i -> {
            Shipment s=shipmentRows.get((Long)i.getArgument(0));
            if(s==null) return Optional.empty();
            ShipmentRepository.ShipmentLinks links=mock(ShipmentRepository.ShipmentLinks.class);
            when(links.getId()).thenReturn(s.getId()); when(links.getOrderId()).thenReturn(s.getOrderId());
            when(links.getPurchaseOrderId()).thenReturn(s.getPurchaseOrderId());
            return Optional.of(links);
        });
        when(shipments.findByOrderIdOrderByIdAsc(anyLong())).thenAnswer(i ->
                shipmentRows.values().stream().filter(s -> Objects.equals(s.getOrderId(),i.getArgument(0))).toList());
        when(shipments.findByPurchaseOrderIdOrderByIdAsc(anyLong())).thenAnswer(i ->
                shipmentRows.values().stream().filter(s -> Objects.equals(s.getPurchaseOrderId(),i.getArgument(0))).toList());
        when(shipments.findByShipmentTypeAndStatusNot(eq(ShipmentType.INBOUND),eq(ShipmentStatus.DELIVERED))).thenAnswer(i ->
                shipmentRows.values().stream().filter(s -> s.getShipmentType()==ShipmentType.INBOUND && s.getStatus()!=ShipmentStatus.DELIVERED).toList());
        when(shipments.existsByDriverIdAndStatusIn(anyLong(),anyCollection())).thenAnswer(i ->
                shipmentRows.values().stream().anyMatch(s -> Objects.equals(s.getDriverId(),i.getArgument(0)) && ((Collection<?>)i.getArgument(1)).contains(s.getStatus())));
        when(shipments.existsByVehicleIdAndStatusIn(anyLong(),anyCollection())).thenAnswer(i ->
                shipmentRows.values().stream().anyMatch(s -> Objects.equals(s.getVehicleId(),i.getArgument(0)) && ((Collection<?>)i.getArgument(1)).contains(s.getStatus())));
        doAnswer(i -> { Shipment s=i.getArgument(0); shipmentRows.remove(s.getId()); return null; }).when(shipments).delete(any(Shipment.class));
        when(tracking.saveAndFlush(any(ShipmentTracking.class))).thenAnswer(i -> { ShipmentTracking t=i.getArgument(0); gps.add(t); return t; });
        when(tracking.findByShipmentIdOrderByRecordedAtAscIdAsc(anyLong())).thenAnswer(i ->
                gps.stream().filter(t -> Objects.equals(t.getShipmentId(),i.getArgument(0))).toList());
        when(movements.save(any(StockMovement.class))).thenAnswer(i -> { StockMovement m=i.getArgument(0); ledger.add(m); return m; });
        when(statuses.save(any(ShipmentStatusHistory.class))).thenAnswer(i -> { ShipmentStatusHistory h=i.getArgument(0); history.add(h); return h; });

        stock=new StockService(inventories,products,shipments,catalog,movements,poRepo);
        fleet=new FleetService(drivers,vehicles,shipments,catalog);
        tracker=new ShipmentService(shipments,tracking,locations,products,catalog,stock,orderRepo,poRepo,statuses,fleet,mock(SupplierProductRepository.class),
                false,"Warehouse","Supplier","PAP",1);
        sales=new OrderService(orderRepo,customers,shipments,catalog,stock,tracker);
        procurement=new PurchaseOrderService(poRepo,suppliers,shipments,catalog,stock,tracker,mock(SupplierProductRepository.class));
    }

    @Test void salesOrderReservesDispatchesAndCompletesExactlyOnce() {
        assertThrows(ApiException.class, () -> sales.setStatus(10L,CustomerOrderStatus.DISPATCHED));
        sales.setStatus(10L,CustomerOrderStatus.VERIFIED);
        sales.setStatus(10L,CustomerOrderStatus.CONFIRMED);
        sales.setStatus(10L,CustomerOrderStatus.CONFIRMED);
        balances(100,30,70);
        sales.setStatus(10L,CustomerOrderStatus.PROCESSING);
        sales.setStatus(10L,CustomerOrderStatus.PACKED);
        sales.setStatus(10L,CustomerOrderStatus.DISPATCHED);
        sales.setStatus(10L,CustomerOrderStatus.DISPATCHED);
        balances(70,0,70);
        assertEquals(1,shipmentRows.size());
        assertEquals(10L,shipmentRows.get(1L).getOrderId());
        tracker.assign(1L,1L,1L);
        assertEquals(DriverStatus.ON_DELIVERY,driver.getStatus());
        assertEquals(VehicleStatus.ON_DELIVERY,vehicle.getStatus());
        tracker.status(1L,ShipmentStatus.DELIVERED);
        sales.setStatus(10L,CustomerOrderStatus.DELIVERED);
        balances(70,0,70);
        assertEquals(CustomerOrderStatus.DELIVERED,order.getStatus());
        assertEquals(DriverStatus.AVAILABLE,driver.getStatus());
        assertEquals(VehicleStatus.AVAILABLE,vehicle.getStatus());
        assertEquals(List.of(StockMovementType.RESERVED,StockMovementType.DISPATCHED),ledger.stream().map(StockMovement::getType).toList());
        assertEquals(List.of("IN_TRANSIT","DELIVERED"),history.stream().map(ShipmentStatusHistory::getNewStatus).toList());
        assertEquals(13.0,shipmentRows.get(1L).getCurrentLatitude());
    }

    @Test void confirmedCancellationReleasesReservationWithoutChangingPhysicalStock() {
        sales.setStatus(10L,CustomerOrderStatus.VERIFIED);
        sales.setStatus(10L,CustomerOrderStatus.CONFIRMED);
        sales.setStatus(10L,CustomerOrderStatus.CANCELLED);
        sales.setStatus(10L,CustomerOrderStatus.CANCELLED);
        balances(100,0,100);
        assertEquals(2,ledger.size());
        assertEquals(StockMovementType.RELEASED,ledger.get(1).getType());
        assertTrue(shipmentRows.isEmpty());
    }

    @Test void insufficientStockAndDirectShipmentCannotConsumeReservedUnits() {
        order.setQuantity(101);
        sales.setStatus(10L,CustomerOrderStatus.VERIFIED);
        assertThrows(ApiException.class,()->sales.setStatus(10L,CustomerOrderStatus.CONFIRMED));
        assertEquals(CustomerOrderStatus.VERIFIED,order.getStatus());
        assertTrue(ledger.isEmpty());
        order.setQuantity(80);
        sales.setStatus(10L,CustomerOrderStatus.CONFIRMED);
        assertThrows(ApiException.class,()->stock.dispatch(1L,21,false,StockReference.adjustment("Direct shipment")));
        assertThrows(ApiException.class,()->stock.adjustStock(1L,-21,"Adjustment"));
        balances(100,80,20);
    }

    @Test void purchasePartialReceiptAndShipmentDeliveryCreditOnlyRemainingQuantity() {
        procurement.setStatus(20L,PurchaseOrderStatus.SENT);
        assertEquals(50L,stock.incomingByProduct().get(1L));
        procurement.setStatus(20L,PurchaseOrderStatus.SHIPPED);
        assertEquals(50L,stock.incomingByProduct().get(1L)); // Shipment + PO count once.
        procurement.receive(20L,20);
        procurement.receive(20L,20);
        assertEquals(PurchaseOrderStatus.PARTIALLY_RECEIVED,po.getStatus());
        balances(120,0,120);
        assertEquals(30L,stock.incomingByProduct().get(1L));
        assertEquals(30,stock.get(1L).inbound().get(0).quantity());
        assertThrows(ApiException.class,()->procurement.receive(20L,10));
        assertThrows(ApiException.class,()->procurement.receive(20L,51));
        tracker.status(1L,ShipmentStatus.DELIVERED);
        procurement.receive(20L,50);
        tracker.status(1L,ShipmentStatus.DELIVERED);
        balances(150,0,150);
        assertEquals(50,po.getReceivedQuantity());
        assertEquals(PurchaseOrderStatus.RECEIVED,po.getStatus());
        assertFalse(stock.incomingByProduct().containsKey(1L));
        assertEquals(List.of(20,30),ledger.stream().map(StockMovement::getQuantity).toList());
    }

    @Test void fullPurchaseReceiptViaOrderUpdatesShipmentAndCannotCreditAgain() {
        procurement.setStatus(20L,PurchaseOrderStatus.SENT);
        procurement.setStatus(20L,PurchaseOrderStatus.SHIPPED);
        procurement.setStatus(20L,PurchaseOrderStatus.RECEIVED);
        procurement.setStatus(20L,PurchaseOrderStatus.RECEIVED);
        balances(150,0,150);
        assertEquals(ShipmentStatus.DELIVERED,shipmentRows.get(1L).getStatus());
        assertEquals(1,ledger.size());
    }

    @Test void cancellingPartiallyReceivedPoKeepsCreditedStockAndCancelsRemainder() {
        procurement.setStatus(20L,PurchaseOrderStatus.SENT);
        procurement.setStatus(20L,PurchaseOrderStatus.SHIPPED);
        procurement.receive(20L,20);
        procurement.setStatus(20L,PurchaseOrderStatus.CANCELLED);
        balances(120,0,120);
        assertEquals(20,po.getReceivedQuantity());
        assertEquals(PurchaseOrderStatus.CANCELLED,po.getStatus());
        assertTrue(shipmentRows.isEmpty());
        assertFalse(stock.incomingByProduct().containsKey(1L));
        assertThrows(ApiException.class,()->procurement.receive(20L,30));
        assertEquals("CANCELLED",history.get(history.size()-1).getNewStatus());
    }

    @Test void directShipmentCancellationRestoresStockAndReleasesFleet() {
        tracker.create(new CreateShipmentRequest(1L,2L,1L,10,ShipmentType.OUTBOUND,null,null,null));
        tracker.assign(1L,1L,1L);
        tracker.cancel(1L);
        balances(100,0,100);
        assertEquals(DriverStatus.AVAILABLE,driver.getStatus());
        assertEquals(VehicleStatus.AVAILABLE,vehicle.getStatus());
        assertEquals(List.of(-10,10),ledger.stream().map(StockMovement::getQuantity).toList());
        assertThrows(ApiException.class,()->tracker.cancel(1L));
    }

    @Test void fleetRejectsDoubleAllocationAndInsufficientCapacity() {
        tracker.create(new CreateShipmentRequest(1L,2L,1L,10,ShipmentType.OUTBOUND,null,null,null));
        tracker.create(new CreateShipmentRequest(1L,2L,1L,15,ShipmentType.OUTBOUND,null,null,null));
        vehicle.setCapacityKg(new BigDecimal("5"));
        assertThrows(ApiException.class,()->tracker.assign(1L,1L,1L));
        assertNull(shipmentRows.get(1L).getDriverId());
        vehicle.setCapacityKg(new BigDecimal("100"));
        tracker.assign(1L,1L,1L);
        assertThrows(ApiException.class,()->tracker.assign(2L,1L,1L));
        tracker.status(1L,ShipmentStatus.DELIVERED);
        tracker.assign(2L,1L,1L);
        assertEquals(DriverStatus.ON_DELIVERY,driver.getStatus());
    }

    @Test void dispatchRequiresExplicitCustomerLocation() {
        sales.setStatus(10L,CustomerOrderStatus.VERIFIED);
        sales.setStatus(10L,CustomerOrderStatus.CONFIRMED);
        sales.setStatus(10L,CustomerOrderStatus.PROCESSING);
        sales.setStatus(10L,CustomerOrderStatus.PACKED);
        customer.setLocationId(null);
        assertThrows(ApiException.class,()->sales.setStatus(10L,CustomerOrderStatus.DISPATCHED));
        assertEquals(CustomerOrderStatus.PACKED,order.getStatus());
        balances(100,30,70);
        assertTrue(shipmentRows.isEmpty());
    }

    @Test void linkedShipmentsMustBeCancelledThroughTheirOwner() {
        procurement.setStatus(20L,PurchaseOrderStatus.SENT);
        procurement.setStatus(20L,PurchaseOrderStatus.SHIPPED);
        assertThrows(ApiException.class,()->tracker.cancel(1L));
        assertEquals(50L,stock.incomingByProduct().get(1L));
    }

    private void balances(int physical,int reserved,int available) {
        assertEquals(physical,inventory.getOnHand());
        assertEquals(reserved,inventory.getReservedQuantity());
        assertEquals(available,inventory.getAvailableQuantity());
    }
    private static void setId(Object object,Long id) throws Exception {
        Field field=object.getClass().getDeclaredField("id"); field.setAccessible(true); field.set(object,id);
    }
    private static Location location(Long id,String name,String type,double lat,double lng) {
        Location l=new Location(); l.setId(id); l.setName(name); l.setType(type); l.setLatitude(lat); l.setLongitude(lng); return l;
    }
}
