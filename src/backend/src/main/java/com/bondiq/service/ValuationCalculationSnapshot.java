package com.bondiq.service;

import com.bondiq.calculation.daycount.DayCountContext;

public record ValuationCalculationSnapshot(
        int schemaVersion,
        Long bondTermsId,
        int bondTermsVersion,
        YieldConventionSnapshot yieldConvention,
        boolean endOfMonthConvention,
        int cashFlowCount) {

    public record YieldConventionSnapshot(
            String compoundingMethod,
            int frequencyPerYear,
            String timeDayCountConventionCode,
            DayCountContext timeDayCountContext) {
    }
}
