package com.dundermufflin.backend.ai;

import com.dundermufflin.backend.dto.AiDtos.*;
import com.dundermufflin.backend.dto.AnalyticsDtos.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.service.AnalyticsService;
import com.dundermufflin.backend.service.SupplierRecommendationService;
import org.springframework.beans.factory.ObjectProvider;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiServiceTest {
    private final AnalyticsService analytics = mock(AnalyticsService.class);
    private final SupplierRecommendationService suppliers = mock(SupplierRecommendationService.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<AiGateway> gateways = mock(ObjectProvider.class);
    private final AiGateway gateway = mock(AiGateway.class);
    private static final Instant NOW = Instant.parse("2026-12-18T09:00:00Z");

    private static Dashboard snapshot(List<InventoryForecast> items, List<OperationalAlert> alerts) {
        return new Dashboard(NOW, new Kpis(0,0,0,0,0,items.size(),100,80,20,1,0,0,0,0,0,0,0),
            new ShipmentFlow(0,0,0,0,0), new DeliveryPerformance(0,0,0,null), items, alerts);
    }
    private static InventoryForecast product(long id) {
        return new InventoryForecast(id, "SKU"+id, "Paper-"+id, "reams", 100, 20, 80, 30,
            DemandSource.CONFIGURED, 5, 0, 0, 0, 210, 2.67, 2, LocalDate.of(2026,12,20), Risk.CRITICAL,
            List.of(), new RestockAdvice(700,true,3,1));
    }
    private static OperationalAlert alert(long id, String type) {
        return new OperationalAlert("alert"+id, AlertType.STOCKOUT_RISK, Severity.HIGH,
            type, id, "PRIVATE-REFERENCE-"+id, "PRIVATE-NOTE-"+id);
    }
    private AiService ready() {
        when(gateways.getIfAvailable()).thenReturn(gateway);
        when(gateway.ready()).thenReturn(true);
        when(analytics.dashboard()).thenReturn(snapshot(List.of(product(1), product(2)), List.of(alert(1,"PRODUCT"), alert(2,"PRODUCT"), alert(3,"SHIPMENT"))));
        when(gateway.answer(anyString(), anyString())).thenReturn("Review the restock advice.");
        return new AiService(analytics, gateways, suppliers, true);
    }
    @Test void disabledStatusAndRequestDoNotTouchAnalyticsOrProvider() {
        AiService ai=new AiService(analytics, gateways, suppliers, false);
        assertEquals(new AiStatus(false,false,State.DISABLED),ai.status());
        assertEquals(503,assertThrows(ApiException.class, () -> ai.insights()).getStatusCode().value());
        verifyNoInteractions(analytics, gateways, gateway);
    }
    @Test void enabledWithoutProviderIsUnavailableRatherThanCrashing() {
        AiService ai=new AiService(analytics, gateways, suppliers, true);
        assertEquals(new AiStatus(true,false,State.NOT_CONFIGURED),ai.status());
        assertEquals(503,assertThrows(ApiException.class, () -> ai.insights()).getStatusCode().value());
        verifyNoInteractions(analytics, gateway);
    }
    @Test void groundedResponseUsesSeparateSystemPromptAndOnlySelectedProduct() {
        AiService ai=ready();
        assertEquals(new AiStatus(true,true,State.READY), ai.status());
        var response=ai.ask(new AskRequest("Why are we at risk?",1L));
        assertEquals("Review the restock advice.",response.answer());
        assertEquals(NOW,response.snapshotAt());
        assertEquals(1L,response.productId());
        assertEquals(1,response.includedProducts());
        assertEquals(1,response.includedAlerts());
        assertFalse(response.contextTruncated());
        var prompt=org.mockito.ArgumentCaptor.forClass(String.class);
        verify(gateway).answer(eq(AiContextBuilder.SYSTEM),prompt.capture());
        assertTrue(prompt.getValue().contains("SKU1"));
        assertFalse(prompt.getValue().contains("SKU2"));
        assertFalse(prompt.getValue().contains("PRIVATE-REFERENCE"));
        assertFalse(prompt.getValue().contains("PRIVATE-NOTE"));
        assertTrue(prompt.getValue().contains("restockAdvice=RestockAdvice[quantity=700"));
        assertTrue(prompt.getValue().contains("Why are we at risk?"));
    }
    @Test void boundsContextAndReportsTruncation() {
        AiService ai=ready();
        when(analytics.dashboard()).thenReturn(snapshot(
            IntStream.rangeClosed(1,40).mapToObj(AiServiceTest::product).toList(),
            IntStream.rangeClosed(1,40).mapToObj(i -> alert(i,"PRODUCT")).toList()));
        var result=ai.insights();
        assertEquals(20,result.includedProducts());
        assertEquals(20,result.includedAlerts());
        assertTrue(result.contextTruncated());
        verify(gateway).answer(anyString(),contains("Products shown: 20 of 40"));
    }
    @Test void unknownProductAndInvalidQuestionNeverReachProvider() {
        AiService ai=ready();
        assertEquals(404,assertThrows(ApiException.class, () -> ai.ask(new AskRequest("check",99L))).getStatusCode().value());
        assertEquals(400,assertThrows(ApiException.class, () -> ai.ask(new AskRequest(" ",null))).getStatusCode().value());
        assertEquals(400,assertThrows(ApiException.class, () -> ai.ask(new AskRequest("a".repeat(1001),null))).getStatusCode().value());
        assertEquals(400,assertThrows(ApiException.class, () -> ai.ask(new AskRequest("check",0L))).getStatusCode().value());
        verify(gateway,never()).answer(anyString(),anyString());
    }
    @Test void providerErrorIsSanitizedAndNextRequestCanProceed() {
        AiService ai=ready();
        when(gateway.answer(anyString(),anyString())).thenThrow(new IllegalStateException("secret-api-key"))
            .thenReturn("try again success");
        ApiException error=assertThrows(ApiException.class,ai::insights);
        assertEquals(502,error.getStatusCode().value());
        assertFalse(error.getReason().contains("secret-api-key"));
        assertEquals("try again success",ai.insights().answer());
    }
    @Test void blankProviderResponseIsNotReportedAsSuccess() {
        AiService ai=ready();
        when(gateway.answer(anyString(),anyString())).thenReturn(" ");
        assertEquals(502,assertThrows(ApiException.class,ai::insights).getStatusCode().value());
    }
    @Test void concurrentProviderCallsAreBoundedAndPermitsReleased() throws Exception {
        AiService ai=ready();
        var entered=new CountDownLatch(2); var finish=new CountDownLatch(1);
        when(gateway.answer(anyString(),anyString())).thenAnswer(call -> {
            entered.countDown();
            if (!finish.await(5,TimeUnit.SECONDS)) throw new IllegalStateException("Test wait timed out");
            return "ok";
        });
        var pool=Executors.newFixedThreadPool(2);
        try {
            var first=pool.submit(ai::insights); var second=pool.submit(ai::insights);
            assertTrue(entered.await(5,TimeUnit.SECONDS));
            assertEquals(429,assertThrows(ApiException.class,ai::insights).getStatusCode().value());
            finish.countDown();
            assertEquals("ok",first.get(5,TimeUnit.SECONDS).answer());
            assertEquals("ok",second.get(5,TimeUnit.SECONDS).answer());
            assertEquals("ok",ai.insights().answer());
        } finally { finish.countDown(); pool.shutdownNow(); }
    }
    @Test void scopedRequestIncludesSupplierRecommendation() {
        AiService ai=ready();
        when(suppliers.recommend(1L,"BALANCED",null,null)).thenReturn(
            new SupplierRecommendationService.Recommendations(1L,SupplierRecommendationService.Mode.BALANCED,20,2,null,"No supplier",List.of()));
        ai.ask(new AskRequest("Which supplier?",1L));
        verify(gateway).answer(anyString(),contains("recommendedSupplierId=null"));
    }
}
