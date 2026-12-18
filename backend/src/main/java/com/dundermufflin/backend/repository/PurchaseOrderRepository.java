package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findAllByOrderByIdDesc();
    Optional<PurchaseOrder> findByOrderNumberIgnoreCase(String orderNumber);
    boolean existsByOrderNumberIgnoreCaseAndIdNot(String orderNumber, Long id);
    List<PurchaseOrder> findBySupplierIdOrderByIdDesc(Long supplierId);
    List<PurchaseOrder> findByProductId(Long productId);
    List<PurchaseOrder> findByProductIdAndStatusIn(Long productId, Collection<PurchaseOrderStatus> statuses);
    List<PurchaseOrder> findByStatusIn(Collection<PurchaseOrderStatus> statuses);
    long countByStatusIn(Collection<PurchaseOrderStatus> statuses);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from PurchaseOrder e where e.id = :id")
    Optional<PurchaseOrder> findLockedById(@Param("id") Long id);
}
