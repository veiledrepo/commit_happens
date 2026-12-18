package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface DriverRepository extends JpaRepository<Driver, Long> {
    List<Driver> findAllByOrderByIdAsc();
    List<Driver> findByStatusOrderByIdAsc(DriverStatus status);
    Optional<Driver> findByLicenceIgnoreCase(String licence);
    boolean existsByLicenceIgnoreCaseAndIdNot(String licence, Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Driver e where e.id = :id")
    Optional<Driver> findLockedById(@Param("id") Long id);
}
