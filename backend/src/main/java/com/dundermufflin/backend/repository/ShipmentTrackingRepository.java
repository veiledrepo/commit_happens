package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface ShipmentTrackingRepository extends JpaRepository<ShipmentTracking, Long> {
    List<ShipmentTracking> findByShipmentIdOrderByRecordedAtAscIdAsc(Long shipmentId);
    List<ShipmentTracking> findByShipmentIdInOrderByRecordedAtAscIdAsc(Collection<Long> ids);
    void deleteByShipmentId(Long shipmentId);
    Optional<ShipmentTracking> findFirstByShipmentIdOrderByRecordedAtDescIdDesc(Long shipmentId);
}
