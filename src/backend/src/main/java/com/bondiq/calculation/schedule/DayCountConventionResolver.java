package com.bondiq.calculation.schedule;

import com.bondiq.calculation.daycount.Act360DayCount;
import com.bondiq.calculation.daycount.Act365FixedDayCount;
import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.ActActIsdaDayCount;
import com.bondiq.calculation.daycount.DayCountConvention;
import com.bondiq.calculation.daycount.Thirty360UsBondBasisDayCount;
import com.bondiq.calculation.daycount.ThirtyE360EurobondDayCount;
import com.bondiq.calculation.daycount.ThirtyE360IsdaDayCount;

import java.util.List;
import java.util.Locale;

public final class DayCountConventionResolver {

    private static final List<String> SUPPORTED_CODES = List.of(
            "ACT_365_FIXED", "ACT_360", "ACT_ACT_ISDA", "ACT_ACT_ICMA",
            "THIRTY_360_US", "THIRTY_E_360", "THIRTY_E_360_ISDA");

    private DayCountConventionResolver() {
    }

    public static DayCountConvention fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Day-count convention is required");
        }
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "ACT_365_FIXED" -> new Act365FixedDayCount();
            case "ACT_360" -> new Act360DayCount();
            case "ACT_ACT_ISDA" -> new ActActIsdaDayCount();
            case "ACT_ACT_ICMA" -> new ActActIcmaDayCount();
            case "THIRTY_360_US" -> new Thirty360UsBondBasisDayCount();
            case "THIRTY_E_360" -> new ThirtyE360EurobondDayCount();
            case "THIRTY_E_360_ISDA" -> new ThirtyE360IsdaDayCount();
            default -> throw new IllegalArgumentException("Unsupported day-count convention: " + code);
        };
    }

    public static String toCode(DayCountConvention convention) {
        if (convention == null) {
            throw new IllegalArgumentException("Day-count convention is required");
        }
        return SUPPORTED_CODES.stream()
                .filter(code -> fromCode(code).name().equals(convention.name()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unsupported day-count convention: " + convention.name()));
    }
}
