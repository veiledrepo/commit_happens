package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    List<Customer> findAllByOrderByIdAsc();
    List<Customer> findByStatusOrderByIdAsc(CustomerStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Customer e where e.id = :id")
    Optional<Customer> findLockedById(@Param("id") Long id);
}
