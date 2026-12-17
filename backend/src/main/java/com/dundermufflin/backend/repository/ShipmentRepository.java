package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    List<Shipment> findAllByOrderByIdDesc();
    List<Shipment> findByTrackingNumberStartingWithAndStatusNot(String prefix, ShipmentStatus status);
    Optional<Shipment> findByTrackingNumber(String trackingNumber);
    List<Shipment> findByShipmentTypeAndStatusNot(ShipmentType type, ShipmentStatus status);
    // Read only the immutable links before locking the owner, without caching an unlocked entity.
    interface ShipmentLinks {
        Long getId();
        Long getOrderId();
        Long getPurchaseOrderId();
    }
    @Query("select s.id as id, s.orderId as orderId, s.purchaseOrderId as purchaseOrderId from Shipment s where s.id = :id")
    Optional<ShipmentLinks> findLinksById(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shipment s where s.id = :id")
    Optional<Shipment> findLockedById(@Param("id") Long id);
    List<Shipment> findByOrderIdOrderByIdAsc(Long orderId);
    List<Shipment> findByPurchaseOrderIdOrderByIdAsc(Long purchaseOrderId);
    boolean existsByDriverIdAndStatusIn(Long driverId, Collection<ShipmentStatus> statuses);
    boolean existsByVehicleIdAndStatusIn(Long vehicleId, Collection<ShipmentStatus> statuses);
    boolean existsByDriverIdAndStatusInAndIdNot(Long driverId, Collection<ShipmentStatus> statuses, Long id);
    boolean existsByVehicleIdAndStatusInAndIdNot(Long vehicleId, Collection<ShipmentStatus> statuses, Long id);
    List<Shipment> findByShipmentTypeAndStatusIn(ShipmentType type, Collection<ShipmentStatus> statuses);
}
