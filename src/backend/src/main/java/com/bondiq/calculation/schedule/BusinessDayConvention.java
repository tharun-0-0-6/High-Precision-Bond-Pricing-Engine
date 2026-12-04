package com.bondiq.calculation.schedule;

import java.util.Locale;

public enum BusinessDayConvention {
    FOLLOWING,
    MODIFIED_FOLLOWING,
    PRECEDING,
    MODIFIED_PRECEDING,
    UNADJUSTED;

    public static BusinessDayConvention fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Business-day convention is required");
        }
        try {
            return valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported business-day convention: " + code, exception);
        }
    }
}
