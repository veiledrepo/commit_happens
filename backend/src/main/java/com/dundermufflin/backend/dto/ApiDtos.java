package com.dundermufflin.backend.dto;

import com.dundermufflin.backend.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {}

    public record LocationRequest(@NotBlank @Size(max=150) String name,
        @NotBlank @Size(max=50) String type, @Size(max=255) String address,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @Size(max=100) String city, @Size(max=100) String state, @Size(max=20) String postalCode,
        @Size(max=2) String countryCode, Boolean active) {
        public LocationRequest(String name,String type,String address,Double latitude,Double longitude) {
            this(name,type,address,latitude,longitude,null,null,null,null,null);
        }
    }
    public record LocationResponse(Long id, String name, String type, String address, Double latitude, Double longitude,
        String city,String state,String postalCode,String countryCode,Boolean active) {}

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
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @PositiveOrZero @Digits(integer=6,fraction=3) BigDecimal speedKmh,
        @DecimalMin("0") @DecimalMax(value="360",inclusive=false) @Digits(integer=3,fraction=3) BigDecimal heading,
        @PositiveOrZero @Digits(integer=7,fraction=3) BigDecimal accuracyM,
        @Size(max=1000) String note) {
        public LocationUpdate(Double latitude,Double longitude) {
            this(latitude,longitude,null,null,null,null);
        }
    }

    public record TrackingResponse(Long id, Long shipmentId, Double latitude, Double longitude,
        ShipmentStatus status, Instant recordedAt, BigDecimal speedKmh, BigDecimal heading, BigDecimal accuracyM, String locationSource, String note) {}

    // Exact keys currently read by frontend/frontend/src/services/shipmentService.js.
    // Additional metadata is safe to use from future frontend components.
    public record ShipmentResponse(Long id, String trackingNumber, String origin, String destination,
        ShipmentStatus status, double lat, double lng, double destLat, double destLng,
        Instant updatedAt, List<List<Double>> path, ShipmentType shipmentType,
        Long sourceId, Long destinationId, Long productId, String productName, Integer quantity,
        Instant createdAt, Instant expectedDeliveryAt, Instant deliveredAt, boolean delayed,
        String customer, boolean simulated,
        Long driverId, Long vehicleId, Long orderId, Long purchaseOrderId, Instant dispatchedAt,
        BigDecimal heading, BigDecimal speedKmh, String paused, String note, String delayReason) {}

    public record InventoryRequest(@NotNull @PositiveOrZero Integer onHand,
        @NotNull @DecimalMin("0") Double dailyUse,
        @NotNull @PositiveOrZero Integer leadTimeDays) {}

    public record InboundResponse(Long shipmentId, Integer quantity, long etaDays, Instant expectedDeliveryAt) {}
    public record InventoryResponse(Long id, String sku, String name, String unit,
        Integer onHand, Double dailyUse, Integer leadTimeDays,
        List<InboundResponse> inbound, Instant updatedAt,
        Integer available, Integer reserved, long incoming, Integer reorderLevel, Integer safetyStock, String location) {}

    public record RestockRequest(@NotNull @Positive Long productId, @NotNull @Positive Integer quantity,
        Boolean expedite, Long sourceId, Long destinationId) {
        public RestockRequest {
            expedite = Boolean.TRUE.equals(expedite);
        }
    }
}
