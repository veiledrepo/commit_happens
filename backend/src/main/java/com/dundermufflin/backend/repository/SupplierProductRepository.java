package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierProductRepository extends JpaRepository<SupplierProduct, SupplierProductId> {
    @Modifying
    @Query(value="INSERT INTO supplier_products (supplier_id, product_id, active) VALUES (:supplierId, :productId, true) ON CONFLICT DO NOTHING", nativeQuery=true)
    void recordReceipt(@Param("supplierId") Long supplierId, @Param("productId") Long productId);
    List<SupplierProduct> findByIdSupplierId(Long supplierId);
    List<SupplierProduct> findByIdProductIdAndActiveTrue(Long productId);
}
