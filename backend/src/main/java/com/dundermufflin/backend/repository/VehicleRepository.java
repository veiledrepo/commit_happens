package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findAllByOrderByIdAsc();
    List<Vehicle> findByStatusOrderByIdAsc(VehicleStatus status);
    Optional<Vehicle> findByRegistrationNumberIgnoreCase(String registrationNumber);
    boolean existsByRegistrationNumberIgnoreCaseAndIdNot(String registrationNumber, Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Vehicle e where e.id = :id")
    Optional<Vehicle> findLockedById(@Param("id") Long id);
}
