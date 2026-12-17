package com.dundermufflin.backend.service;

import java.time.*;

final class UtcTime {
    private UtcTime() {}
    static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
    static LocalDateTime local(Instant v) { return v == null ? null : LocalDateTime.ofInstant(v, ZoneOffset.UTC); }
    static Instant instant(LocalDateTime v) { return v == null ? null : v.toInstant(ZoneOffset.UTC); }
    static long etaDays(LocalDateTime arrival, LocalDateTime now) {
        // The frontend forecasts in whole days, and treats overdue arrivals as due today.
        return Math.max(0, Duration.between(now, arrival).toSeconds() + 86399) / 86400;
    }
}
