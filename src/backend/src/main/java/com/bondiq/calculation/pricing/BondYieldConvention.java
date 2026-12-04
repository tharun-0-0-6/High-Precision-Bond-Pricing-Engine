package com.bondiq.calculation.pricing;

import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.daycount.DayCountConvention;

import java.util.Set;

public record BondYieldConvention(
        YieldCompoundingMethod compoundingMethod,
        int frequencyPerYear,
        DayCountConvention timeDayCountConvention,
        DayCountContext timeDayCountContext) {

    private static final Set<Integer> SUPPORTED_FREQUENCIES = Set.of(1, 2, 4, 12);

    public BondYieldConvention {
        if (compoundingMethod == null || timeDayCountConvention == null || timeDayCountContext == null) {
            throw new IllegalArgumentException("Yield compounding and time day-count conventions are required");
        }
        if (!SUPPORTED_FREQUENCIES.contains(frequencyPerYear)) {
            throw new IllegalArgumentException("Yield frequency must be one of 1, 2, 4, or 12");
        }
    }
}
