package com.dundermufflin.backend.service;

import com.dundermufflin.backend.exception.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;

final class ServiceChecks {
    private ServiceChecks() {}

    static String required(String value, String field, int max) {
        String result = optional(value, field, max);
        if (result == null) throw ApiException.badRequest(field + " is required");
        return result;
    }

    static String optional(String value, String field, int max) {
        if (value == null || value.isBlank()) return null;
        String result = value.trim();
        if (result.length() > max) throw ApiException.badRequest(field + " exceeds " + max + " characters");
        return result;
    }

    static int positive(Integer value, String field) {
        if (value == null || value <= 0) throw ApiException.badRequest(field + " must be positive");
        return value;
    }

    static int nonNegative(Integer value, String field) {
        if (value == null || value < 0) throw ApiException.badRequest(field + " must not be negative");
        return value;
    }

    static BigDecimal decimal(BigDecimal value, String field, int precision, int scale, boolean positive) {
        if (value == null) return null;
        if (value.signum() < 0 || (positive && value.signum() == 0))
            throw ApiException.badRequest(field + (positive ? " must be positive" : " must not be negative"));
        try {
            BigDecimal rounded = value.setScale(scale, RoundingMode.UNNECESSARY);
            if (rounded.precision() > precision) throw new ArithmeticException();
            return rounded;
        } catch (ArithmeticException ex) {
            throw ApiException.badRequest(field + " exceeds supported precision");
        }
    }
}
