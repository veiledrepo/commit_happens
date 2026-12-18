package com.dundermufflin.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "inventory")
public class Inventory {
    @Id @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "on_hand", nullable = false)
    private Integer onHand = 0;

    @Column(name = "daily_use", nullable = false)
    private Double dailyUse = 0.0;

    @Column(name = "lead_time_days", nullable = false)
    private Integer leadTimeDays = 5;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "reserved_quantity", nullable = false)
    private Integer reservedQuantity = 0;

    @Column(name = "reorder_level", nullable = false)
    private Integer reorderLevel = 0;

    @Column(name = "safety_stock", nullable = false)
    private Integer safetyStock = 0;

    @Column(name = "storage_location", length = 100)
    private String storageLocation;

    @Version
    @Column(nullable = false)
    private Long version;

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Integer getOnHand() { return onHand; }
    public void setOnHand(Integer onHand) { this.onHand = onHand; }
    public Double getDailyUse() { return dailyUse; }
    public void setDailyUse(Double dailyUse) { this.dailyUse = dailyUse; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public Integer getReservedQuantity() { return reservedQuantity; }
    public void setReservedQuantity(Integer reservedQuantity) { this.reservedQuantity = reservedQuantity; }
    public Integer getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(Integer reorderLevel) { this.reorderLevel = reorderLevel; }
    public Integer getSafetyStock() { return safetyStock; }
    public void setSafetyStock(Integer safetyStock) { this.safetyStock = safetyStock; }
    public String getStorageLocation() { return storageLocation; }
    public void setStorageLocation(String storageLocation) { this.storageLocation = storageLocation; }
    public Long getVersion() { return version; }

    /** Physical stock less outstanding reservations; no redundant persisted counter. */
    public int getAvailableQuantity() {
        return onHand - reservedQuantity;
    }
}
