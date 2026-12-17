package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.StockMovement;
import org.springframework.data.repository.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

/** Persist new events and read history; deliberately no delete or bulk-update API. */
public interface StockMovementRepository extends Repository<StockMovement, Long> {
    <S extends StockMovement> S save(S event);
    Optional<StockMovement> findById(Long id);
    Page<StockMovement> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
    Page<StockMovement> findByProductIdOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);
    List<StockMovement> findByOrderIdOrderByCreatedAtAscIdAsc(Long orderId);
    List<StockMovement> findByPurchaseOrderIdOrderByCreatedAtAscIdAsc(Long purchaseOrderId);
    List<StockMovement> findByShipmentIdOrderByCreatedAtAscIdAsc(Long shipmentId);
}
