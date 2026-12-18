package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SupplierProductRepository extends JpaRepository<SupplierProduct, SupplierProductId> {
    List<SupplierProduct> findByIdSupplierId(Long supplierId);
    List<SupplierProduct> findByIdProductIdAndActiveTrue(Long productId);
}
