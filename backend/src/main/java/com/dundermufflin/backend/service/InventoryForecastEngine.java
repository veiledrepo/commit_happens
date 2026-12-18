package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.AnalyticsDtos.*;
import com.dundermufflin.backend.dto.ApiDtos.*;
import java.time.*;
import java.util.*;

/** Pure, deterministic forecast. No external model, database writes or assumed arrivals. */
final class InventoryForecastEngine {
    static final int HORIZON = 30;
    static final int HISTORY_DAYS = 7;
    static final int SAFETY_DAYS = 2;
    static final int TARGET_DAYS = 21;
    static final int PACK_SIZE = 10;

    record Demand(double rate, DemandSource source) {}

    static Demand demand(Double configured, Map<LocalDate, Long> dispatched, LocalDate today) {
        // An explicitly maintained usage estimate is authoritative. Otherwise require
        // at least three distinct observed dispatch days, treating other completed days as zero.
        if (configured != null && configured > 0 && Double.isFinite(configured) && configured <= Integer.MAX_VALUE)
            return new Demand(configured, DemandSource.CONFIGURED);
        double weighted = 0;
        int observed = 0;
        for (int i = 1; i <= HISTORY_DAYS; i++) {
            long qty = Math.max(0, dispatched.getOrDefault(today.minusDays(HISTORY_DAYS + 1L - i), 0L));
            if (qty > 0) observed++;
            weighted += (double) qty * i;
        }
        double rate = weighted / (HISTORY_DAYS * (HISTORY_DAYS + 1) / 2.0);
        return observed >= 3 && rate > 0 && rate <= Integer.MAX_VALUE
            ? new Demand(rate, DemandSource.DISPATCH_HISTORY) : new Demand(0, DemandSource.NO_DATA);
    }

    static InventoryForecast forecast(InventoryResponse item, Demand demand, Instant now, Set<Long> delayedShipmentIds) {
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        int available = Math.max(0, item.available());
        int lead = Math.max(0, item.leadTimeDays());
        double daily = demand.rate();
        long reorder = Math.max(Math.max(0, item.reorderLevel()), ceil(daily * (lead + (double) SAFETY_DAYS) + Math.max(0, item.safetyStock())));
        // Only dated, non-overdue and non-delayed arrivals are credited. PO quantities
        // are deduplicated in StockService; unknown ETAs still count toward incoming.
        Map<Long, Long> arrivals = new TreeMap<>();
        long scheduled = 0;
        for (InboundResponse inbound : item.inbound()) {
            if (inbound.expectedDeliveryAt() == null || inbound.expectedDeliveryAt().isBefore(now)
                || (inbound.shipmentId() != null && delayedShipmentIds.contains(inbound.shipmentId()))) continue;
            Duration wait = Duration.between(now, inbound.expectedDeliveryAt());
            long day = wait.toDays() + (wait.minusDays(wait.toDays()).isZero() ? 0 : 1);
            // ETA uses elapsed whole/partial days, not the client's local midnight.
            arrivals.merge(day, (long) inbound.quantity(), Long::sum);
            scheduled += inbound.quantity();
        }
        List<ProjectionPoint> points = new ArrayList<>();
        double remaining = available;
        Integer stockout = null;
        for (int day = 0; day <= HORIZON; day++) {
            remaining += arrivals.getOrDefault((long) day, 0L);
            points.add(new ProjectionPoint(day, today.plusDays(day), Math.round(remaining)));
            if (daily > 0 && remaining < daily && stockout == null) stockout = day;
            remaining = Math.max(0, remaining - daily);
        }

        long withinLead = arrivals.entrySet().stream().filter(e -> e.getKey() <= lead).mapToLong(Map.Entry::getValue).sum();
        // Determine whether a shortage occurs through normal lead time even beyond
        // the visible chart. Walk only arrival dates, never a potentially huge day loop.
        boolean critical = daily > 0 && shortageBeforeArrival(available, daily, arrivals, lead);
        Risk risk = daily == 0 ? Risk.NO_DATA : critical ? Risk.CRITICAL
            : available + withinLead <= reorder ? Risk.HIGH : Risk.OK;
        RestockAdvice advice = null;
        if (risk == Risk.CRITICAL || risk == Risk.HIGH) {
            boolean expedite = risk == Risk.CRITICAL;
            int eta = expedite ? Math.max(1, (int) Math.ceil(lead / 2.0)) : lead;
            long targetDay = (long) lead + TARGET_DAYS;
            long withinTarget = arrivals.entrySet().stream().filter(e -> e.getKey() <= targetDay).mapToLong(Map.Entry::getValue).sum();
            double gap = Math.max(daily * targetDay + Math.max(0, item.safetyStock()) - available - withinTarget, daily * 3);
            // A single restock uses a PostgreSQL INTEGER. Cap at the largest whole pack.
            int quantity = (int) Math.min((Integer.MAX_VALUE / PACK_SIZE) * (long) PACK_SIZE, Math.ceil(gap / PACK_SIZE) * PACK_SIZE);
            advice = new RestockAdvice(quantity, expedite, eta, stockout == null ? null : Math.max(0, eta - stockout));
        }
        Double cover = daily > 0 && Double.isFinite(available / daily) ? available / daily : null;
        return new InventoryForecast(item.id(), item.sku(), item.name(), item.unit(), item.onHand(), item.reserved(), available,
            daily, demand.source(), lead, item.incoming(), scheduled, Math.max(0, item.incoming() - scheduled), reorder,
            cover, stockout, stockout == null ? null : today.plusDays(stockout), risk, List.copyOf(points), advice);
    }

    private static boolean shortageBeforeArrival(double stock, double daily, Map<Long, Long> arrivals, int lead) {
        long previous = 0;
        for (var entry : arrivals.entrySet()) {
            long day = entry.getKey();
            if (day > lead) break;
            double consumption = daily * (day - previous);
            if (stock < consumption) return true;
            stock = stock - consumption + entry.getValue();
            previous = day;
        }
        return stock < daily * (lead - previous + 1L);
    }
    private static long ceil(double n) { return (long) Math.ceil(n); }
}
