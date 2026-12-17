package com.dundermufflin.backend.service;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UtcTimeTest {
    @Test void roundsFutureEtaUpAndOverdueToToday() {
        LocalDateTime now=LocalDateTime.of(2026,12,17,0,0);
        assertEquals(0,UtcTime.etaDays(now.minusDays(2),now));
        assertEquals(1,UtcTime.etaDays(now.plusHours(2),now));
        assertEquals(2,UtcTime.etaDays(now.plusHours(25),now));
    }
    @Test void timestampsUseUtc() {
        Instant instant=Instant.parse("2026-12-17T12:00:00Z");
        assertEquals(instant,UtcTime.instant(UtcTime.local(instant)));
    }
}
