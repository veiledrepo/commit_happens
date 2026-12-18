package com.dundermufflin.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_DB_INTEGRATION", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"app.demo.compatibility=false"})
@ActiveProfiles("dev")
class BackendApplicationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json = JsonMapper.builder().build();

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) { IsolatedTestDatabase.configure(properties); }

    private String uuid() { return UUID.randomUUID().toString().substring(0, 12); }

    private HttpResponse<String> send(String method, String path, Object body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
            .timeout(Duration.ofSeconds(20)).header("Accept", "application/json");
        if (body == null) builder.method(method, HttpRequest.BodyPublishers.noBody());
        else builder.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode call(String method, String path, Object body, int status) throws Exception {
        var result = send(method, path, body);
        assertEquals(status, result.statusCode(), method + " " + path + ": " + result.body());
        return result.body().isBlank() ? null : json.readTree(result.body());
    }

    private JsonNode get(String path) throws Exception { return call("GET", path, null, 200); }
    private long create(String path, Map<String,?> body) throws Exception { return call("POST",path,body,201).path("id").asLong(); }
    private void status(String path, String value) throws Exception { call("PUT", path + "/status", Map.of("status",value),200); }
    private JsonNode find(JsonNode rows, String field, long value) {
        for (JsonNode row : rows) if (row.path(field).asLong(-1) == value) return row;
        fail("Missing record " + field + "=" + value); return null;
    }
    private long location(String name) throws Exception {
        for (JsonNode row : get("/locations")) if (row.path("name").asString().equals(name)) return row.path("id").asLong();
        fail("Missing seeded location " + name); return 0;
    }
    private void stock(long id, int onHand, int reserved) throws Exception {
        var product = get("/products/" + id);
        assertEquals(onHand, product.path("onHand").asInt());
        assertEquals(reserved, product.path("reserved").asInt());
        assertEquals(onHand-reserved, product.path("available").asInt());
    }

    @Test void migrationsHealthAndReadContracts() throws Exception {
        assertEquals("UP", get("/health").path("database").asString());
        assertTrue(jdbc.queryForObject("select count(*) from databasechangelog", Long.class) >= 14);
        for (String path : List.of("/locations","/products","/customers","/suppliers","/orders",
                "/purchase-orders","/drivers","/vehicles","/stock-movements","/shipments","/inventory",
                "/alerts","/analytics/inventory","/analytics/alerts"))
            assertTrue(get(path).isArray(), path);
        assertTrue(get("/analytics/dashboard").path("kpis").isObject());
        assertEquals("DISABLED", get("/ai/status").path("state").asString());
        call("POST","/ai/ask",Map.of("question","Which product is at risk?"),503);
        call("POST","/shipments",Map.of("origin","HQ","destination","Mysuru"),400);
        var invalid = call("POST","/restock-shipments", Map.of("productId",1,"quantity",0),400);
        assertTrue(invalid.path("fields").has("quantity"), invalid.toString());
        call("GET","/products/999999999",null,404);
        var preflight = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/products"))
            .header("Origin","http://localhost:5173").header("Access-Control-Request-Method","PUT")
            .header("Access-Control-Request-Headers","content-type").method("OPTIONS",HttpRequest.BodyPublishers.noBody()).build();
        var response=http.send(preflight,HttpResponse.BodyHandlers.ofString());
        assertEquals(200,response.statusCode());
        assertEquals("http://localhost:5173",response.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
    }

    @Test void orderDispatchFleetDeliveryAndPartialReceiptAreConsistent() throws Exception {
        String code=uuid();
        long customerLocation=location("Mysuru Store"), supplierLocation=location("Demo Paper Supplier");
        long product=create("/products",Map.of("sku","IT-"+code,"name","Integration paper","unit","ream",
            "available",100,"reorderLevel",20,"unitWeightKg",1));
        long customer=create("/customers",Map.of("name","Integration customer "+code,"locationId",customerLocation,"status","Active"));
        long supplier=create("/suppliers",Map.of("name","Integration supplier "+code,"locationId",supplierLocation,"leadTimeDays",4,"status","Active"));
        long driver=create("/drivers",Map.of("name","Integration driver "+code,"licence","IT-"+code,"status","Available"));
        long vehicle=create("/vehicles",Map.of("reg","IT-"+code,"type","Truck","capacityKg",500,"status","Available"));
        long order=create("/orders",Map.of("number","SO-"+code,"customerId",customer,"productId",product,"quantity",30,
            "expectedDeliveryAt",Instant.now().plus(Duration.ofDays(1)).toString(),"status","Received"));
        status("/orders/"+order,"Verified"); status("/orders/"+order,"Confirmed");
        stock(product,100,30);
        call("POST","/stock-movements",Map.of("productId",product,"quantity",-71,"reason","Cannot consume reservations"),409);
        stock(product,100,30);
        status("/orders/"+order,"Processing"); status("/orders/"+order,"Packed"); status("/orders/"+order,"Dispatched");
        stock(product,70,0);
        var shipment=find(get("/shipments"),"orderId",order); long shipmentId=shipment.path("id").asLong();
        call("PUT","/shipments/"+shipmentId+"/assignment",Map.of("driverId",driver,"vehicleId",vehicle),200);
        assertEquals("On delivery",get("/drivers/"+driver).path("status").asString());
        call("PUT","/shipments/"+shipmentId+"/location",Map.of("latitude",12.4,"longitude",76.8,"speedKmh",40),200);
        status("/shipments/"+shipmentId,"DELIVERED");
        var delivered=get("/shipments/"+shipmentId);
        assertEquals("DELIVERED",delivered.path("status").asString());
        assertEquals(delivered.path("destLat").asDouble(),delivered.path("lat").asDouble(),1e-8);
        assertEquals(delivered.path("destLng").asDouble(),delivered.path("lng").asDouble(),1e-8);
        var history=get("/shipments/"+shipmentId+"/tracking");
        assertEquals("DELIVERED",history.get(history.size()-1).path("status").asString());
        status("/shipments/"+shipmentId,"DELIVERED");
        assertEquals(history.size(),get("/shipments/"+shipmentId+"/tracking").size());
        call("PUT","/shipments/"+shipmentId+"/location",Map.of("latitude",12.5,"longitude",76.8),409);
        assertEquals("Delivered",get("/orders/"+order).path("status").asString());
        assertEquals("Available",get("/drivers/"+driver).path("status").asString());
        assertEquals("Available",get("/vehicles/"+vehicle).path("status").asString());

        long po=create("/purchase-orders",Map.of("number","PO-"+code,"supplierId",supplier,"productId",product,
            "quantity",50,"expected",LocalDate.now(ZoneOffset.UTC).plusDays(4).toString(),"status","Draft"));
        status("/purchase-orders/"+po,"Sent"); status("/purchase-orders/"+po,"Shipped");
        assertEquals(50,get("/products/"+product).path("incoming").asLong());
        long inbound=find(get("/shipments"),"purchaseOrderId",po).path("id").asLong();
        call("POST","/purchase-orders/"+po+"/receive",Map.of("received",20),200);
        stock(product,90,0);
        call("POST","/purchase-orders/"+po+"/receive",Map.of("received",20),200);
        stock(product,90,0);
        assertEquals(30,get("/products/"+product).path("incoming").asLong());
        status("/shipments/"+inbound,"DELIVERED");
        stock(product,120,0);
        assertEquals("Received",get("/purchase-orders/"+po).path("status").asString());
        assertEquals(0,get("/products/"+product).path("incoming").asLong());
        status("/shipments/"+inbound,"DELIVERED");
        stock(product,120,0);
        assertTrue(get("/shipments/"+inbound+"/status-history").size()>=2);
        var ledger=send("GET","/stock-movements?productId="+product,null);
        assertEquals(200,ledger.statusCode());
        assertEquals(5,json.readTree(ledger.body()).size()); // initial, reservation, dispatch, two receipts
        assertEquals("5",ledger.headers().firstValue("X-Total-Count").orElseThrow());
        var forecast=get("/analytics/inventory/"+product);
        assertEquals(120,forecast.path("available").asInt());
        assertEquals(0,forecast.path("incoming").asLong());
        assertEquals(31,forecast.path("projection").size());
    }

    @Test void concurrentConfirmationCannotOversellAndCancellationReleasesReservation() throws Exception {
        String code=uuid();
        long product=create("/products",Map.of("sku","RACE-"+code,"name","Concurrent paper","available",100));
        long customer=create("/customers",Map.of("name","Race customer "+code,"locationId",location("Mysuru Store")));
        long first=create("/orders",Map.of("number","R1-"+code,"customerId",customer,"productId",product,"quantity",80));
        long second=create("/orders",Map.of("number","R2-"+code,"customerId",customer,"productId",product,"quantity",80));
        status("/orders/"+first,"Verified"); status("/orders/"+second,"Verified");
        var pool=Executors.newFixedThreadPool(2);
        try {
            var one=pool.submit(() -> send("PUT","/orders/"+first+"/status",Map.of("status","Confirmed")));
            var two=pool.submit(() -> send("PUT","/orders/"+second+"/status",Map.of("status","Confirmed")));
            int a=one.get(25,TimeUnit.SECONDS).statusCode(), b=two.get(25,TimeUnit.SECONDS).statusCode();
            assertEquals(Set.of(200,409),new HashSet<>(List.of(a,b)));
            stock(product,100,80);
            status("/orders/"+(a==200?first:second),"Cancelled");
            stock(product,100,0);
        } finally { pool.shutdownNow(); }
    }

    @Test void supplierOfferingScorecardAndRecommendation() throws Exception {
        String code=uuid();
        long product=create("/products",Map.of("sku","CP3-"+code,"name","CP3 paper","unit","ream","available",100));
        long location=location("Demo Paper Supplier");
        long a=create("/suppliers",Map.of("name","CP3 A "+code,"locationId",location,"leadTimeDays",2,"status","Active"));
        long b=create("/suppliers",Map.of("name","CP3 B "+code,"locationId",location,"leadTimeDays",4,"status","Active"));
        call("PUT","/suppliers/"+b+"/products/"+product,Map.of("leadTimeDays",4,"maxOrderQuantity",100,"active",true),200);
        long po=create("/purchase-orders",Map.of("number","CP3-"+code,"supplierId",a,"productId",product,"quantity",20,
            "expected",LocalDate.now(ZoneOffset.UTC).plusDays(2).toString(),"status","Draft"));
        status("/purchase-orders/"+po,"Sent"); status("/purchase-orders/"+po,"Shipped");
        call("POST","/purchase-orders/"+po+"/receive",Map.of("received",10),200);
        assertEquals(1,get("/suppliers/"+a+"/products").size());
        call("POST","/purchase-orders/"+po+"/receive",Map.of("received",20),200);
        call("PUT","/suppliers/"+a+"/products/"+product,Map.of("leadTimeDays",2,"maxOrderQuantity",100,"active",true),200);
        var list=get("/suppliers/scorecard?productId="+product+"&sortBy=reliability&order=desc");
        assertEquals(2,list.size()); assertEquals(a,list.get(0).path("supplierId").asLong());
        assertEquals(100.0,list.get(0).path("reliabilityScore").asDouble());
        assertTrue(list.get(1).path("reliabilityScore").isNull());
        var recommendation=get("/suppliers/recommendations?productId="+product+"&mode=URGENT&requiredQuantity=50&deadlineDays=3");
        assertEquals(a,recommendation.path("recommendedSupplierId").asLong());
        var view=get("/suppliers/scorecard/view?productId="+product+"&sortBy=RELIABILITY_AND_TIME&order=DESC&requiredQuantity=50&needByDays=3");
        assertEquals("RELIABILITY_AND_TIME",view.path("sortedBy").asString());
        assertEquals("DESC",view.path("order").asString());
        assertEquals(a,view.path("recommendedSupplierId").asLong());
        assertEquals(a,view.path("suppliers").get(0).path("supplierId").asLong());
        assertTrue(view.path("suppliers").get(1).path("combinedScore").isNull());
        assertEquals("URGENT",view.path("mode").asString());
        var fastest=get("/suppliers/scorecard/view?productId="+product+"&sortBy=DELIVERY_TIME&order=DESC");
        assertEquals(b,fastest.path("suppliers").get(0).path("supplierId").asLong());
        assertTrue(get("/suppliers/scorecard/view?sortBy=RELIABILITY_AND_TIME&order=ASC").path("suppliers").isArray());
        call("GET","/suppliers/scorecard/view?sortBy=unknown",null,400);
        var impossible=get("/suppliers/recommendations?productId="+product+"&requiredQuantity=500&deadlineDays=0");
        assertTrue(impossible.path("recommendedSupplierId").isNull());
        call("PUT","/suppliers/"+a+"/products/"+product,Map.of("active",false),200);
        assertEquals(1,get("/suppliers/scorecard?productId="+product).size());
        stock(product,120,0);
    }
    @Test void monitoringLifecycleAndApproval() throws Exception {
        String code=uuid();
        long product=create("/products",Map.of("sku","CP4-"+code,"name","CP4 paper","unit","ream","available",100,"reorderLevel",50));
        long supplier=create("/suppliers",Map.of("name","CP4 supplier "+code,"locationId",location("Demo Paper Supplier"),"leadTimeDays",2,"status","Active"));
        long history=create("/purchase-orders",Map.of("number","CP4-"+code,"supplierId",supplier,"productId",product,"quantity",10,
            "expected",LocalDate.now(ZoneOffset.UTC).plusDays(2).toString(),"status","Draft"));
        status("/purchase-orders/"+history,"Sent"); status("/purchase-orders/"+history,"Shipped");
        call("POST","/purchase-orders/"+history+"/receive",Map.of("received",10),200);
        call("PUT","/suppliers/"+supplier+"/products/"+product,Map.of("leadTimeDays",2,"maxOrderQuantity",1000,"active",true),200);
        call("PUT","/inventory/"+product,Map.of("onHand",40,"dailyUse",10,"leadTimeDays",5),200);
        assertEquals("SUCCESS",call("POST","/monitoring/run",null,200).path("status").asString());
        long alertId=0;
        for(var alert:get("/monitoring/alerts?limit=500")) if(alert.path("entityId").asLong()==product&&alert.path("type").asString().equals("STOCKOUT_RISK")) {
            alertId=alert.path("id").asLong(); assertEquals("CRITICAL",alert.path("severity").asString());
        }
        assertTrue(alertId>0);
        var rec=find(get("/monitoring/recommendations?limit=500"),"productId",product);
        long recId=rec.path("id").asLong();
        int qty=rec.path("quantity").asInt();
        assertEquals(supplier,rec.path("supplierId").asLong());
        call("POST","/monitoring/run",null,200);
        assertEquals(recId,find(get("/monitoring/recommendations?limit=500"),"productId",product).path("id").asLong());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM inventory_alerts WHERE alert_key=? AND status='OPEN'",Integer.class,"STOCKOUT_RISK:"+product));
        call("POST","/monitoring/recommendations/"+recId+"/approve",Map.of("supplierId",supplier,"quantity",qty+1),409);
        var approved=call("POST","/monitoring/recommendations/"+recId+"/approve",Map.of("supplierId",supplier,"quantity",qty),200);
        long po=approved.path("purchaseOrderId").asLong();
        assertTrue(po>0); assertEquals("APPROVED",approved.path("status").asString());
        assertEquals(po,call("POST","/monitoring/recommendations/"+recId+"/approve",Map.of("supplierId",supplier,"quantity",qty),200).path("purchaseOrderId").asLong());
        assertEquals("Draft",get("/purchase-orders/"+po).path("status").asString());
        call("POST","/monitoring/run",null,200);
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM restock_recommendations WHERE product_id=? AND status='PENDING'",Integer.class,product));
        call("PUT","/inventory/"+product,Map.of("onHand",500,"dailyUse",10,"leadTimeDays",5),200);
        call("POST","/monitoring/run",null,200);
        assertEquals("RESOLVED",find(get("/monitoring/alerts?status=RESOLVED&limit=500"),"id",alertId).path("status").asString());
        assertEquals("SUCCESS",get("/monitoring/status").path("lastRun").path("status").asString());
        assertTrue(get("/monitoring/history?limit=2").size()<=2);
        call("GET","/monitoring/alerts?status=unknown",null,400);
        call("GET","/monitoring/history?limit=501",null,400);
    }
    @Test void routeOptimizerContract() throws Exception {
        var locations=get("/locations");
        long from=locations.get(0).path("id").asLong();
        long to=0;
        for(var loc:locations)if(loc.path("id").asLong()!=from &&
            (loc.path("latitude").asDouble()!=locations.get(0).path("latitude").asDouble() ||
             loc.path("longitude").asDouble()!=locations.get(0).path("longitude").asDouble())) {to=loc.path("id").asLong();break;}
        assertTrue(to>0);
        var result=call("POST","/routes/optimize",Map.of("sourceId",from,"destinationId",to,"vehicleType","Van"),200);
        assertEquals("estimate",result.path("provider").asString());
        assertEquals(from,result.path("sourceId").asLong());
        assertTrue(result.path("routes").get(0).path("recommended").asBoolean());
        assertTrue(result.path("routes").get(0).path("tollKm").isNull());
        call("POST","/routes/optimize",Map.of("sourceId",from,"destinationId",from),400);
        call("POST","/routes/optimize",Map.of("sourceId",from,"destinationId",to,"vehicleType","plane"),400);
    }
}
