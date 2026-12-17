package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.ShipmentStatusHistory;
import org.springframework.data.repository.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

/** Persist new events and read history; deliberately no delete or bulk-update API. */
public interface ShipmentStatusHistoryRepository extends Repository<ShipmentStatusHistory, Long> {
    <S extends ShipmentStatusHistory> S save(S event);
    Optional<ShipmentStatusHistory> findById(Long id);
    Page<ShipmentStatusHistory> findAllByOrderByRecordedAtDescIdDesc(Pageable pageable);
    List<ShipmentStatusHistory> findByShipmentIdOrderByRecordedAtAscIdAsc(Long shipmentId);
    List<ShipmentStatusHistory> findByTrackingNumberOrderByRecordedAtAscIdAsc(String trackingNumber);
}
