package com.dundermufflin.backend.monitoring;

import java.time.Instant;

public final class MonitoringDtos {
    private MonitoringDtos() {}
    public record Run(long id, String triggerType, Instant startedAt, Instant finishedAt, String status,
                      int productsChecked, int activeAlerts, int pendingRecommendations, String error) {}
    public record Alert(long id, String alertKey, String type, String severity, String entityType, long entityId,
                        String reference, String message, String status, Instant firstSeenAt,
                        Instant lastSeenAt, Instant resolvedAt) {}
    public record Recommendation(long id, long productId, String productName, Long supplierId, String supplierName,
                                 int quantity, Integer deadlineDays, Integer estimatedDeliveryDays, String risk,
                                 String warning, String status, Instant createdAt, Instant updatedAt,
                                 Long purchaseOrderId, Instant approvedAt) {}
    public record Status(boolean enabled, long intervalMs, Run lastRun, int activeAlerts, int pendingRecommendations) {}
}
