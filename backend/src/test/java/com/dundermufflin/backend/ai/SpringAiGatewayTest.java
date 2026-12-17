package com.dundermufflin.backend.ai;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class SpringAiGatewayTest {
    @Test void gatewayIsAbsentUnlessExplicitlyEnabled() {
        try (var context=new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of("app.ai.enabled","false")));
            context.register(SpringAiGateway.class);
            context.refresh();
            assertEquals(0,context.getBeansOfType(AiGateway.class).size());
        }
    }
    @Test void missingKeyLeavesProviderNotReadyWithoutFailingContext() {
        try (var context=new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",Map.of(
                "app.ai.enabled","true","app.ai.api-key","")));
            context.register(SpringAiGateway.class);
            context.refresh();
            assertFalse(context.getBean(AiGateway.class).ready());
        }
    }
    @Test void onlyHttpsOrLoopbackHttpAllowedAndNoUserInfoOrQuery() {
        assertTrue(SpringAiGateway.validBaseUrl("https://api.openai.com/v1"));
        assertTrue(SpringAiGateway.validBaseUrl("http://127.0.0.1:11434/v1"));
        assertFalse(SpringAiGateway.validBaseUrl("http://api.openai.com/v1"));
        assertFalse(SpringAiGateway.validBaseUrl("https://user:pass@api.openai.com/v1"));
        assertFalse(SpringAiGateway.validBaseUrl("https://api.openai.com/v1?api_key=secret"));
    }
}
