package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos;
import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusinessApiContractTest {
    private static final List<Class<?>> CONTROLLERS=List.of(
            CustomerController.class,SupplierController.class,ProductController.class,OrderController.class,
            PurchaseOrderController.class,DriverController.class,VehicleController.class,
            CatalogController.class,ShipmentController.class,InventoryController.class,
            StockMovementController.class,AlertController.class,HealthController.class);

    @Test void frontendCrudRoutesExistWithoutDuplicateMappings() {
        Set<String> routes=new HashSet<>();
        for (Class<?> controller : CONTROLLERS) {
            String base=controller.getAnnotation(RequestMapping.class).value()[0];
            for (Method m:controller.getDeclaredMethods()) {
                if (m.isAnnotationPresent(GetMapping.class)) add(routes,base,m.getAnnotation(GetMapping.class).value(),RequestMethod.GET);
                if (m.isAnnotationPresent(PostMapping.class)) add(routes,base,m.getAnnotation(PostMapping.class).value(),RequestMethod.POST);
                if (m.isAnnotationPresent(PutMapping.class)) add(routes,base,m.getAnnotation(PutMapping.class).value(),RequestMethod.PUT);
                if (m.isAnnotationPresent(DeleteMapping.class)) add(routes,base,m.getAnnotation(DeleteMapping.class).value(),RequestMethod.DELETE);
                RequestMapping mapping=m.getAnnotation(RequestMapping.class);
                if(mapping!=null) for(RequestMethod verb:mapping.method()) add(routes,base,mapping.value(),verb);
            }
        }
        for (String resource : List.of("orders","customers","products","suppliers","purchase-orders","drivers","vehicles")) {
            String base="/api/"+resource;
            for(String route:List.of("GET "+base,"POST "+base,"GET "+base+"/{id}","PUT "+base+"/{id}","DELETE "+base+"/{id}"))
                assertTrue(routes.contains(route),route);
        }
        for (String route:List.of("GET /api/locations","GET /api/health","GET /api/inventory",
                "GET /api/shipments","POST /api/shipments","GET /api/shipments/tracking-number/{number}",
                "PUT /api/shipments/{id}/status","DELETE /api/shipments/{id}","POST /api/restock-shipments",
                "PUT /api/shipments/{id}/assignment","GET /api/drivers/available","GET /api/vehicles/available",
                "POST /api/purchase-orders/{id}/receive","GET /api/stock-movements","POST /api/stock-movements",
                "GET /api/shipments/{id}/status-history")) assertTrue(routes.contains(route),route);
        assertFalse(routes.contains("PUT /api/stock-movements/{id}"));
        assertFalse(routes.contains("DELETE /api/stock-movements/{id}"));
    }

    @Test void responseFieldsMatchFrontendAndAcceptEchoedFullRows() {
        verifyShape(CustomerRequest.class,CustomerResponse.class,"id","name","contact","email","phone","city","status");
        verifyShape(SupplierRequest.class,SupplierResponse.class,"id","name","contact","city","leadTimeDays","onTimeRate","status","phone");
        verifyShape(ProductWriteRequest.class,ProductStockResponse.class,"id","sku","name","unit","category","price",
                "available","reserved","incoming","reorderLevel","location");
        verifyShape(OrderRequest.class,OrderResponse.class,"id","number","customerId","productId","quantity","date","status");
        verifyShape(PurchaseRequest.class,PurchaseResponse.class,"id","number","supplierId","productId","quantity","expected","received","status");
        verifyShape(DriverRequest.class,DriverResponse.class,"id","name","phone","licence","status");
        verifyShape(VehicleRequest.class,VehicleResponse.class,"id","reg","type","capacityKg","maintenanceDue","status");
    }

    @Test void exactStatusLabelsRoundTripAndInvalidLabelsFail() {
        assertEquals("On hold",BusinessDtos.display(CustomerOrderStatus.ON_HOLD));
        assertEquals("Partially received",BusinessDtos.display(PurchaseOrderStatus.PARTIALLY_RECEIVED));
        assertEquals("Mini truck",BusinessDtos.display(VehicleType.MINI_TRUCK));
        assertEquals("On delivery",BusinessDtos.display(DriverStatus.ON_DELIVERY));
        assertEquals("Under maintenance",BusinessDtos.display(VehicleStatus.UNDER_MAINTENANCE));
        assertEquals(CustomerOrderStatus.ON_HOLD,BusinessDtos.parse(CustomerOrderStatus.class,"On hold"));
        assertEquals(PurchaseOrderStatus.PARTIALLY_RECEIVED,BusinessDtos.parse(PurchaseOrderStatus.class,"PARTIALLY_RECEIVED"));
        assertNull(BusinessDtos.parse(CustomerStatus.class,null));
        assertEquals(400,assertThrows(ApiException.class,()->BusinessDtos.parse(PurchaseOrderStatus.class,"Arrived")).getStatusCode().value());
    }

    @Test void productSupersetSeparatesPhysicalReservedAvailableAndIncoming() {
        Product p=new Product(); p.setId(1L); p.setSku("PAP"); p.setName("Paper"); p.setUnit("ream");
        p.setUnitPrice(new BigDecimal("280.00"));
        Inventory i=new Inventory(); i.setOnHand(500); i.setReservedQuantity(100); i.setReorderLevel(150);
        var row=ProductStockResponse.from(new ProductManagementService.ProductStock(p,i,200L));
        assertEquals("ream",row.unit()); assertEquals(500,row.onHand()); assertEquals(100,row.reserved());
        assertEquals(400,row.available()); assertEquals(200L,row.incoming()); assertEquals(150,row.reorderLevel());
    }

    @Test void partialStatusUpdateUsesPathIdAndDoesNotCopyReadOnlyFields() throws Exception {
        OrderService service=mock(OrderService.class);
        CustomerOrder o=new CustomerOrder(); o.setOrderNumber("SO-1"); o.setStatus(CustomerOrderStatus.CONFIRMED);
        when(service.update(eq(7L),any(OrderService.Command.class))).thenReturn(o);
        OrderRequest request=record(OrderRequest.class,Map.of("id",999L,"status","Confirmed"));
        OrderResponse response=new OrderController(service).update(7L,request);
        assertEquals("Confirmed",response.status());
        var captured=org.mockito.ArgumentCaptor.forClass(OrderService.Command.class);
        verify(service).update(eq(7L),captured.capture());
        assertEquals(CustomerOrderStatus.CONFIRMED,captured.getValue().status());
        assertNull(captured.getValue().quantity());
        assertNull(captured.getValue().productId());
    }

    @Test void purchaseReceiptDelegatesCumulativeValueAndManualMovementIsRestricted() {
        PurchaseOrderService service=mock(PurchaseOrderService.class);
        PurchaseOrder po=new PurchaseOrder(); po.setQuantity(50); po.setReceivedQuantity(20); po.setStatus(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        when(service.receive(3L,20)).thenReturn(po);
        assertEquals(20,new PurchaseOrderController(service).receive(3L,new ReceiptRequest(20)).received());
        verify(service).receive(3L,20);
        StockService stock=mock(StockService.class);
        StockMovementController c=new StockMovementController(mock(HistoryService.class),stock);
        assertThrows(ApiException.class,()->c.adjust(new StockAdjustmentRequest(1L,40,"Received","bad request")));
        verifyNoInteractions(stock);
    }

    @Test void createAndDeleteUseExpectedHttpStatuses() throws Exception {
        assertEquals(HttpStatus.CREATED,CustomerController.class.getMethod("create",CustomerRequest.class)
                .getAnnotation(ResponseStatus.class).value());
        assertEquals(HttpStatus.NO_CONTENT,CustomerController.class.getMethod("delete",Long.class)
                .getAnnotation(ResponseStatus.class).value());
    }

    private static void add(Set<String> routes,String base,String[] paths,RequestMethod verb) {
        for(String path:paths.length==0?new String[]{""}:paths)
            assertTrue(routes.add(verb+" "+base+path),"Duplicate route "+verb+" "+base+path);
    }
    private static void verifyShape(Class<?> req,Class<?> response,String... fields) {
        Set<String> names=new HashSet<>(); for(RecordComponent c:response.getRecordComponents()) names.add(c.getName());
        assertTrue(names.containsAll(List.of(fields)),response.getSimpleName());
        Set<String> accepted=new HashSet<>(); for(RecordComponent c:req.getRecordComponents()) accepted.add(c.getName());
        assertTrue(accepted.containsAll(names),()->"Full-row edit fields missing from "+req.getSimpleName()+": "+names.stream().filter(n->!accepted.contains(n)).toList());
    }
    private static <T> T record(Class<T> type,Map<String,Object> fields) throws Exception {
        RecordComponent[] components=type.getRecordComponents();
        Class<?>[] types=Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        Object[] values=Arrays.stream(components).map(c->fields.get(c.getName())).toArray();
        return type.getDeclaredConstructor(types).newInstance(values);
    }
}
