package com.dundermufflin.backend.dto;

import com.dundermufflin.backend.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {}

    public record LocationRequest(@NotBlank @Size(max=150) String name,
        @NotBlank @Size(max=50) String type, @Size(max=255) String address,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {}
    public record LocationResponse(Long id, String name, String type, String address, Double latitude, Double longitude) {}

    public record ProductRequest(@NotBlank @Size(max=150) String name,
        @NotBlank @Size(max=60) String sku, @Size(max=30) String unit) {}
    public record ProductResponse(Long id, String name, String sku, String unit) {}

    // Source/destination/product IDs are required for real shipments.
    // origin/destination are accepted only by the explicitly enabled demo adapter.
    public record CreateShipmentRequest(Long sourceId, Long destinationId, Long productId,
        @Positive Integer quantity, ShipmentType shipmentType, Instant expectedDeliveryAt,
        @Size(max=150) String origin, @Size(max=150) String destination) {}

    public record StatusRequest(@NotNull ShipmentStatus status) {}
    public record LocationUpdate(
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {}

    public record TrackingResponse(Long id, Long shipmentId, Double latitude, Double longitude,
        ShipmentStatus status, Instant recordedAt) {}

    // Exact keys currently read by frontend/frontend/src/services/shipmentService.js.
    // Additional metadata is safe to use from future frontend components.
    public record ShipmentResponse(Long id, String trackingNumber, String origin, String destination,
        ShipmentStatus status, double lat, double lng, double destLat, double destLng,
        Instant updatedAt, List<List<Double>> path, ShipmentType shipmentType,
        Long sourceId, Long destinationId, Long productId, String productName, Integer quantity,
        Instant createdAt, Instant expectedDeliveryAt, Instant deliveredAt, boolean delayed,
        String customer, boolean simulated) {}

    public record InventoryRequest(@NotNull @PositiveOrZero Integer onHand,
        @NotNull @DecimalMin("0") Double dailyUse,
        @NotNull @PositiveOrZero Integer leadTimeDays) {}

    public record InboundResponse(Long shipmentId, Integer quantity, long etaDays, Instant expectedDeliveryAt) {}
    public record InventoryResponse(Long id, String sku, String name, String unit,
        Integer onHand, Double dailyUse, Integer leadTimeDays,
        List<InboundResponse> inbound, Instant updatedAt) {}

    public record RestockRequest(@NotNull @Positive Long productId, @NotNull @Positive Integer quantity,
        boolean expedite, Long sourceId, Long destinationId) {}
}
