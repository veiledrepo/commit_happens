package com.dundermufflin.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public final class SupplierScorecardDtos {
    private SupplierScorecardDtos() {}
    public record OfferingRequest(@PositiveOrZero @Digits(integer=12, fraction=2) BigDecimal unitCost,
                                  @PositiveOrZero Integer leadTimeDays, @Positive Integer maxOrderQuantity, Boolean active) {}
    public record Offering(Long supplierId, Long productId, BigDecimal unitCost, Integer leadTimeDays,
                           Integer maxOrderQuantity, boolean active) {}
    public record Scorecard(Long supplierId, String supplierName, Long sourceLocationId, Long productId,
                            Double reliabilityScore, Double averageDeliveryDays, Double onTimeDeliveryRate,
                            Double fulfilmentRate, Double completionRate, long totalOrders, long completedOrders,
                            long measuredOrders, int configuredLeadTimeDays, Integer maxOrderQuantity,
                            BigDecimal unitCost, String status, String confidence, Integer rank) {
        public Scorecard ranked(int position) {
            return new Scorecard(supplierId,supplierName,sourceLocationId,productId,reliabilityScore,averageDeliveryDays,
                onTimeDeliveryRate,fulfilmentRate,completionRate,totalOrders,completedOrders,measuredOrders,
                configuredLeadTimeDays,maxOrderQuantity,unitCost,status,confidence,position);
        }
    }
}
