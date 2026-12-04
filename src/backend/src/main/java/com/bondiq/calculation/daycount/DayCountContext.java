package com.bondiq.calculation.daycount;

import java.math.MathContext;
import java.time.LocalDate;
import java.util.List;

public record DayCountContext(
        Integer couponFrequency,
        List<ReferenceCouponPeriod> referenceCouponPeriods,
        Boolean endOfMonthConvention,
        LocalDate terminationDate) {

    public static final MathContext DECIMAL_MATH_CONTEXT = MathContext.DECIMAL128;

    public DayCountContext {
        if (referenceCouponPeriods == null) {
            referenceCouponPeriods = List.of();
        } else {
            for (ReferenceCouponPeriod period : referenceCouponPeriods) {
                if (period == null) {
                    throw new IllegalArgumentException("Reference coupon periods must not contain null");
                }
            }
            referenceCouponPeriods = List.copyOf(referenceCouponPeriods);
        }
    }

    public static DayCountContext none() {
        return new DayCountContext(null, List.of(), null, null);
    }

    public static DayCountContext icma(int couponFrequency, List<ReferenceCouponPeriod> referenceCouponPeriods) {
        return new DayCountContext(couponFrequency, referenceCouponPeriods, null, null);
    }

    public static DayCountContext withEndOfMonthConvention(boolean endOfMonthConvention) {
        return new DayCountContext(null, List.of(), endOfMonthConvention, null);
    }

    public static DayCountContext withTerminationDate(LocalDate terminationDate) {
        return new DayCountContext(null, List.of(), null, terminationDate);
    }

    public boolean usesEndOfMonthConvention() {
        return endOfMonthConvention == null || endOfMonthConvention;
    }
}
