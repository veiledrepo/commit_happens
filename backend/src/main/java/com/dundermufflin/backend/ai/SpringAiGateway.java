package com.dundermufflin.backend.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.time.Duration;

/** Builds Spring AI explicitly so missing credentials cannot break the core application. */
@Component
@ConditionalOnProperty(name = "app.ai.enabled", havingValue = "true")
public class SpringAiGateway implements AiGateway {
    private static final Logger LOG = LoggerFactory.getLogger(SpringAiGateway.class);
    private final ChatClient client;

    public SpringAiGateway(@Value("${app.ai.api-key:}") String key,
                          @Value("${app.ai.base-url:https://api.openai.com/v1}") String baseUrl,
                          @Value("${app.ai.model:gpt-4o-mini}") String model) {
        ChatClient configured = null;
        if (!key.isBlank() && !model.isBlank() && validBaseUrl(baseUrl)) {
            try {
                var options = OpenAiChatOptions.builder()
                    .apiKey(key.trim()).baseUrl(baseUrl.trim()).model(model.trim())
                    .timeout(Duration.ofSeconds(20)).maxRetries(0).maxCompletionTokens(800)
                    .build();
                configured = ChatClient.create(OpenAiChatModel.builder().options(options).build());
            } catch (RuntimeException failure) {
                // Provider errors can contain headers, URLs or request data. Never log details.
                LOG.warn("AI client could not be configured ({})", failure.getClass().getSimpleName());
            }
        }
        this.client = configured;
    }

    static boolean validBaseUrl(String baseUrl) {
        try {
            URI uri = URI.create(baseUrl.trim());
            String host = uri.getHost();
            if (host == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) return false;
            return "https".equalsIgnoreCase(uri.getScheme()) ||
                ("http".equalsIgnoreCase(uri.getScheme()) &&
                    ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "[::1]".equals(host)));
        } catch (RuntimeException invalid) {
            return false;
        }
    }

    @Override public boolean ready() { return client != null; }

    @Override public String answer(String system, String user) {
        if (!ready()) throw new IllegalStateException("AI provider is not configured");
        // No tools, function callbacks, chat memory or retrieval of arbitrary records.
        return client.prompt().system(system).user(user).call().content();
    }
}
