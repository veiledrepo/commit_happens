package com.dundermufflin.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.dundermufflin.backend.config.DemoAutoMove;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_DB_INTEGRATION",matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
class DemoProfileIntegrationTests {
    @LocalServerPort int port;
    @Autowired ApplicationContext context;
    @DynamicPropertySource static void db(DynamicPropertyRegistry properties) {
        IsolatedTestDatabase.configure(properties);
    }
    @Test void demoLegacyCreateSimulatesAndManualCancellationRestoresStock() throws Exception {
        assertTrue(context.getBeansOfType(DemoAutoMove.class).isEmpty());
        var http=HttpClient.newHttpClient();
        var json=JsonMapper.builder().build();
        var base="http://127.0.0.1:"+port+"/api";
        var products=json.readTree(http.send(HttpRequest.newBuilder(URI.create(base+"/products")).GET().build(),
            HttpResponse.BodyHandlers.ofString()).body());
        long productId=0; int initial=0;
        for (var row:products) if ("PAP-A4-001".equals(row.path("sku").asString())) {
            productId=row.path("id").asLong();initial=row.path("onHand").asInt();break;
        }
        assertTrue(productId>0);
        var result=http.send(HttpRequest.newBuilder(URI.create(base+"/shipments")).timeout(Duration.ofSeconds(20))
            .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString("{\"origin\":\"HQ\",\"destination\":\"Mysuru\"}")).build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(201,result.statusCode(),result.body());
        var shipment=json.readTree(result.body()); long id=shipment.path("id").asLong();
        assertTrue(shipment.path("simulated").asBoolean());
        assertTrue(shipment.path("trackingNumber").asString().startsWith("DEMO-"));
        var step=http.send(HttpRequest.newBuilder(URI.create(base+"/shipments/"+id+"/simulate-step"))
            .POST(HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,step.statusCode(),step.body());
        var cancelled=http.send(HttpRequest.newBuilder(URI.create(base+"/shipments/"+id)).DELETE().build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(204,cancelled.statusCode(),cancelled.body());
        var product=json.readTree(http.send(HttpRequest.newBuilder(URI.create(base+"/products/"+productId)).GET().build(),
            HttpResponse.BodyHandlers.ofString()).body());
        assertEquals(initial,product.path("onHand").asInt());
    }
}
