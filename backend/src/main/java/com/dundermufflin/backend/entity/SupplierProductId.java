package com.dundermufflin.backend.entity;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class SupplierProductId implements Serializable {
    private static final long serialVersionUID = 1L;
    @Column(name = "supplier_id", nullable = false)
    private Long supplierId;
    @Column(name = "product_id", nullable = false)
    private Long productId;
    protected SupplierProductId() {}
    public SupplierProductId(Long supplierId, Long productId) {
        this.supplierId = supplierId;
        this.productId = productId;
    }
    public Long getSupplierId() { return supplierId; }
    public Long getProductId() { return productId; }
    @Override public boolean equals(Object other) {
        return other instanceof SupplierProductId id && Objects.equals(supplierId,id.supplierId) && Objects.equals(productId,id.productId);
    }
    @Override public int hashCode() { return Objects.hash(supplierId, productId); }
}
