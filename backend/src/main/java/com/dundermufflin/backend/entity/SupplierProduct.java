package com.dundermufflin.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "supplier_products")
public class SupplierProduct {
    @EmbeddedId
    private SupplierProductId id;
    @Column(name = "unit_cost", precision = 14, scale = 2)
    private BigDecimal unitCost;
    @Column(name = "lead_time_days")
    private Integer leadTimeDays;
    @Column(name = "max_order_quantity")
    private Integer maxOrderQuantity;
    @Column(nullable = false)
    private boolean active = true;
    protected SupplierProduct() {}
    public SupplierProduct(Long supplierId, Long productId) { id = new SupplierProductId(supplierId, productId); }
    public SupplierProductId getId() { return id; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public Integer getMaxOrderQuantity() { return maxOrderQuantity; }
    public void setMaxOrderQuantity(Integer maxOrderQuantity) { this.maxOrderQuantity = maxOrderQuantity; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
