package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    List<Supplier> findAllByOrderByIdAsc();
    List<Supplier> findByStatusOrderByIdAsc(SupplierStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Supplier e where e.id = :id")
    Optional<Supplier> findLockedById(@Param("id") Long id);
}
