package com.dundermufflin.backend.ai;

import com.dundermufflin.backend.dto.AiDtos.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.service.AnalyticsService;
import com.dundermufflin.backend.service.SupplierRecommendationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.concurrent.Semaphore;

@Service
public class AiService {
    private static final Logger LOG = LoggerFactory.getLogger(AiService.class);
    private static final String INSIGHTS = "Summarize the top operational risks and suggest practical next actions.";
    private final AnalyticsService analytics;
    private final SupplierRecommendationService suppliers;
    private final ObjectProvider<AiGateway> gateways;
    private final boolean enabled;
    // Limit simultaneous external calls per backend instance. Not a public rate limiter.
    private final Semaphore calls = new Semaphore(2);

    public AiService(AnalyticsService analytics, ObjectProvider<AiGateway> gateways, SupplierRecommendationService suppliers,
                     @Value("${app.ai.enabled:false}") boolean enabled) {
        this.analytics = analytics; this.suppliers = suppliers; this.gateways = gateways; this.enabled = enabled;
    }

    public AiStatus status() {
        if (!enabled) return new AiStatus(false, false, State.DISABLED);
        AiGateway gateway = gateways.getIfAvailable();
        boolean ready = gateway != null && gateway.ready();
        return new AiStatus(true, ready, ready ? State.READY : State.NOT_CONFIGURED);
    }

    public AiResponse insights() { return ask(new AskRequest(INSIGHTS, null)); }

    public AiResponse ask(AskRequest request) {
        if (request == null || request.question() == null || request.question().isBlank() || request.question().length() > 1000)
            throw ApiException.badRequest("Question must contain 1–1000 characters");
        if (request.productId() != null && request.productId() <= 0) throw ApiException.badRequest("Product ID must be positive");
        if (!enabled) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI is disabled");
        AiGateway gateway = gateways.getIfAvailable();
        if (gateway == null || !gateway.ready())
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI provider is not configured");
        if (!calls.tryAcquire()) throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "AI is busy; try again shortly");
        try {
            // Analytics owns a short read-only transaction. It ends before the LLM call.
            var snapshot = analytics.dashboard();
            var context = AiContextBuilder.build(snapshot, request.productId(), request.question().trim());
            String supplemental = "";
            if (request.productId() != null) {
                var recommendation = suppliers.recommend(request.productId(), "BALANCED", null, null);
                supplemental = AiContextBuilder.supplierContext(recommendation);
            }
            String response;
            try {
                response = gateway.answer(AiContextBuilder.SYSTEM, supplemental + context.text());
            } catch (RuntimeException failure) {
                LOG.warn("AI request failed ({})", failure.getClass().getSimpleName());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider could not answer; try again later");
            }
            if (response == null || response.isBlank())
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider returned no answer");
            String answer = response.trim();
            if (answer.length() > 6000) answer = answer.substring(0, 6000) + "\n[Answer shortened]";
            return new AiResponse(answer, snapshot.generatedAt(), Instant.now(), request.productId(),
                context.includedProducts(), context.includedAlerts(), context.truncated());
        } finally {
            calls.release();
        }
    }
}
