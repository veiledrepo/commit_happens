package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findAllByOrderByIdDesc();
    Optional<CustomerOrder> findByOrderNumberIgnoreCase(String orderNumber);
    boolean existsByOrderNumberIgnoreCaseAndIdNot(String orderNumber, Long id);
    List<CustomerOrder> findByCustomerIdOrderByIdDesc(Long customerId);
    List<CustomerOrder> findByProductIdAndStatusIn(Long productId, Collection<CustomerOrderStatus> statuses);
    List<CustomerOrder> findByStatusIn(Collection<CustomerOrderStatus> statuses);
    long countByStatusIn(Collection<CustomerOrderStatus> statuses);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CustomerOrder e where e.id = :id")
    Optional<CustomerOrder> findLockedById(@Param("id") Long id);
}
