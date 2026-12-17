package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.AnalyticsDtos.*;
import com.dundermufflin.backend.dto.ApiDtos.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class InventoryForecastEngineTest {
    static final Instant NOW = Instant.parse("2026-12-18T09:00:00Z");
    static final LocalDate TODAY = LocalDate.ofInstant(NOW, ZoneOffset.UTC);

    static InventoryResponse item(int stock, int reserved, double demand, int lead, List<InboundResponse> inbound, long totalIncoming) {
        return new InventoryResponse(1L, "PAPER", "Paper", "reams", stock, demand, lead,
            inbound, NOW, stock-reserved, reserved, totalIncoming, 0, 0, null);
    }
    static InventoryForecast calculate(InventoryResponse item, Set<Long> delayed) {
        return InventoryForecastEngine.forecast(item, InventoryForecastEngine.demand(item.dailyUse(), Map.of(), TODAY), NOW, delayed);
    }
    @Test void reservationsReduceCoverAndCriticalWarning() {
        var f = calculate(item(100, 80, 10, 3, List.of(), 0), Set.of());
        assertEquals(20, f.available());
        assertEquals(2.0, f.daysOfCover());
        assertEquals(2, f.stockoutDay());
        assertEquals(Risk.CRITICAL, f.risk());
        assertTrue(f.recommendation().expedite());
        assertEquals(0, f.recommendation().quantity() % 10);
    }
    @Test void onTimeInboundAvoidsNearTermShortage() {
        var f = calculate(item(20, 0, 10, 3, List.of(new InboundResponse(5L, 500, 2, NOW.plus(Duration.ofDays(2)))), 500), Set.of());
        assertEquals(Risk.OK, f.risk());
        assertEquals(500, f.projection().get(2).stock());
        assertNull(f.stockoutDay());
        assertNull(f.recommendation());
    }
    @Test void overdueUndatedAndExplicitlyDelayedArrivalsAreNotAssumedReceived() {
        var f = calculate(item(20, 0, 10, 3, List.of(
            new InboundResponse(1L, 50, 0, NOW.minusSeconds(1)),
            new InboundResponse(2L, 100, 1, NOW.plusSeconds(60)),
            new InboundResponse(3L, 20, 0, null),
            new InboundResponse(4L, 40, 2, NOW.plus(Duration.ofDays(2)))), 250), Set.of(2L));
        assertEquals(40, f.scheduledIncoming());
        assertEquals(210, f.uncertainIncoming());
        assertEquals(10, f.projection().get(1).stock());
        assertEquals(40, f.projection().get(2).stock());
        assertEquals(Risk.OK, f.risk());
    }
    @Test void aDifferentShipmentDelayDoesNotChangeForecast() {
        var raw = item(100, 0, 10, 3, List.of(new InboundResponse(5L, 100, 2, NOW.plus(Duration.ofDays(2)))), 100);
        assertEquals(calculate(raw, Set.of()), calculate(raw, Set.of(8L)));
    }
    @Test void laterInboundCannotHideShortageAndAdviceUsesTargetWindow() {
        var f = calculate(item(10, 0, 10, 3, List.of(new InboundResponse(5L, 1000, 40, NOW.plus(Duration.ofDays(40)))), 1000), Set.of());
        assertEquals(Risk.CRITICAL, f.risk());
        assertEquals(1, f.stockoutDay());
        assertTrue(f.recommendation().quantity() >= 230);
    }
    @Test void configuredDemandWinsAndSparseHistoryIsNoData() {
        var history = Map.of(TODAY.minusDays(1), 28L, TODAY.minusDays(2), 28L, TODAY.minusDays(3), 28L);
        assertEquals(DemandSource.CONFIGURED, InventoryForecastEngine.demand(5.0, history, TODAY).source());
        var demand = InventoryForecastEngine.demand(0.0, history, TODAY);
        assertEquals(DemandSource.DISPATCH_HISTORY, demand.source());
        assertEquals(18.0, demand.rate());
        assertEquals(DemandSource.NO_DATA, InventoryForecastEngine.demand(0.0, Map.of(TODAY.minusDays(1), 20L), TODAY).source());
    }
    @Test void noDemandHasNullCoverAndNoAdvice() {
        var f = calculate(item(0, 0, 0, 5, List.of(), 0), Set.of());
        assertEquals(Risk.NO_DATA, f.risk());
        assertNull(f.daysOfCover());
        assertNull(f.stockoutDate());
        assertNull(f.recommendation());
    }
    @Test void shortageBeyondChartStillTriggersLeadTimeRisk() {
        var f = calculate(item(400, 0, 10, 50, List.of(), 0), Set.of());
        assertEquals(Risk.CRITICAL, f.risk());
        assertNull(f.stockoutDay());
        assertEquals(31, f.projection().size());
    }
    @Test void veryLargeInputDoesNotCreateUnboundedProjectionOrOverflowAdvice() {
        var f = calculate(item(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE, List.of(), 0), Set.of());
        assertEquals(Risk.CRITICAL, f.risk());
        assertEquals(31, f.projection().size());
        assertEquals(2147483640, f.recommendation().quantity());
    }
}
