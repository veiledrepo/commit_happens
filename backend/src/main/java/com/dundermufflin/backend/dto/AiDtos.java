package com.dundermufflin.backend.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;

public final class AiDtos {
    private AiDtos() {}
    public enum State { DISABLED, NOT_CONFIGURED, READY }
    public record AiStatus(boolean enabled, boolean available, State state) {}
    public record AskRequest(@NotBlank @Size(max = 1000) String question, @Positive Long productId) {}
    public record AiResponse(String answer, Instant snapshotAt, Instant generatedAt, Long productId,
        int includedProducts, int includedAlerts, boolean contextTruncated) {}
}
