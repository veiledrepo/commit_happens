package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.ShipmentStatusHistory;
import com.dundermufflin.backend.entity.StockMovement;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.ShipmentStatusHistoryRepository;
import com.dundermufflin.backend.repository.StockMovementRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class HistoryService {
    private final StockMovementRepository movements;
    private final ShipmentStatusHistoryRepository statuses;

    public HistoryService(StockMovementRepository movements, ShipmentStatusHistoryRepository statuses) {
        this.movements=movements; this.statuses=statuses;
    }

    public StockMovement stockMovement(Long id) {
        return movements.findById(id).orElseThrow(() -> ApiException.notFound("Stock movement not found: "+id));
    }

    public Page<StockMovement> stockMovements(Long productId, Pageable pageable) {
        return productId == null ? movements.findAllByOrderByCreatedAtDescIdDesc(pageable)
                : movements.findByProductIdOrderByCreatedAtDescIdDesc(productId, pageable);
    }

    public List<ShipmentStatusHistory> shipmentHistory(Long shipmentId) {
        return statuses.findByShipmentIdOrderByRecordedAtAscIdAsc(shipmentId);
    }

    public List<ShipmentStatusHistory> shipmentHistory(String trackingNumber) {
        return statuses.findByTrackingNumberOrderByRecordedAtAscIdAsc(trackingNumber);
    }
}
