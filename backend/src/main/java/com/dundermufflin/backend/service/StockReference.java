package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.Shipment;

/** Reference information retained in the inventory ledger even if a shipment is cancelled. */
record StockReference(Long orderId, Long purchaseOrderId, Long shipmentId,
                      String referenceNumber, String reason) {
    static StockReference adjustment(String reason) {
        return new StockReference(null, null, null, null, reason);
    }

    static StockReference order(Long id, String number, String reason) {
        return new StockReference(id, null, null, number, reason);
    }

    static StockReference purchase(Long id, String number, String reason) {
        return new StockReference(null, id, null, number, reason);
    }

    static StockReference shipment(Shipment shipment, String reason) {
        return new StockReference(shipment.getOrderId(), shipment.getPurchaseOrderId(),
                shipment.getId(), shipment.getTrackingNumber(), reason);
    }
}
