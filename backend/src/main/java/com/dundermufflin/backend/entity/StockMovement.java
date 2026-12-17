package com.dundermufflin.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Append-only audit of a stock change, including the resulting balances. */
@Entity
@Table(name = "stock_movements")
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StockMovementType type;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "on_hand_delta", nullable = false)
    private Integer onHandDelta;

    @Column(name = "reserved_delta", nullable = false)
    private Integer reservedDelta;

    @Column(name = "on_hand_after", nullable = false)
    private Integer onHandAfter;

    @Column(name = "reserved_after", nullable = false)
    private Integer reservedAfter;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "purchase_order_id")
    private Long purchaseOrderId;

    @Column(name = "shipment_id")
    private Long shipmentId;

    @Column(name = "reference_number", length = 60)
    private String referenceNumber;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public StockMovementType getType() { return type; }
    public void setType(StockMovementType type) { this.type = type; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public Integer getOnHandDelta() { return onHandDelta; }
    public void setOnHandDelta(Integer onHandDelta) { this.onHandDelta = onHandDelta; }
    public Integer getReservedDelta() { return reservedDelta; }
    public void setReservedDelta(Integer reservedDelta) { this.reservedDelta = reservedDelta; }
    public Integer getOnHandAfter() { return onHandAfter; }
    public void setOnHandAfter(Integer onHandAfter) { this.onHandAfter = onHandAfter; }
    public Integer getReservedAfter() { return reservedAfter; }
    public void setReservedAfter(Integer reservedAfter) { this.reservedAfter = reservedAfter; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getPurchaseOrderId() { return purchaseOrderId; }
    public void setPurchaseOrderId(Long purchaseOrderId) { this.purchaseOrderId = purchaseOrderId; }
    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @PrePersist
    void initialiseTimestamp() {
        if (createdAt == null) createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    @PreUpdate
    @PreRemove
    void preventMutation() {
        throw new IllegalStateException("Audit records are append-only");
    }
}
