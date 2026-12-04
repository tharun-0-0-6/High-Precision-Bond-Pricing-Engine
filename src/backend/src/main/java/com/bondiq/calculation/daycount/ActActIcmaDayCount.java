package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Uses nominal regular coupon reference periods and frequency, including across stubs. */
public final class ActActIcmaDayCount extends AbstractDayCountConvention {

    @Override
    public String name() {
        return "ACT/ACT ICMA";
    }

    @Override
    protected BigDecimal calculateYearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        Integer frequency = context.couponFrequency();
        if (frequency == null || frequency <= 0) {
            throw new IllegalArgumentException("ACT/ACT ICMA requires a positive coupon frequency");
        }
        List<ReferenceCouponPeriod> periods = context.referenceCouponPeriods();
        if (periods.isEmpty()) {
            throw new IllegalArgumentException("ACT/ACT ICMA requires nominal reference coupon periods");
        }
        validateReferencePeriods(periods);

        BigDecimal result = BigDecimal.ZERO;
        LocalDate cursor = startDate;
        for (ReferenceCouponPeriod period : periods) {
            if (!period.endDate().isAfter(cursor)) {
                continue;
            }
            if (period.startDate().isAfter(cursor)) {
                throw new IllegalArgumentException("ACT/ACT ICMA reference periods do not cover the accrual interval");
            }

            LocalDate segmentEnd = period.endDate().isBefore(endDate) ? period.endDate() : endDate;
            long actualDays = ChronoUnit.DAYS.between(cursor, segmentEnd);
            long referenceDays = ChronoUnit.DAYS.between(period.startDate(), period.endDate());
            BigDecimal denominator = BigDecimal.valueOf(referenceDays).multiply(BigDecimal.valueOf(frequency));
            result = result.add(BigDecimal.valueOf(actualDays)
                    .divide(denominator, DayCountContext.DECIMAL_MATH_CONTEXT));
            cursor = segmentEnd;
            if (cursor.equals(endDate)) {
                return result;
            }
        }
        throw new IllegalArgumentException("ACT/ACT ICMA reference periods do not cover the accrual interval");
    }

    private void validateReferencePeriods(List<ReferenceCouponPeriod> periods) {
        Set<ReferenceCouponPeriod> uniquePeriods = new LinkedHashSet<>();
        ReferenceCouponPeriod previous = null;
        for (ReferenceCouponPeriod period : periods) {
            if (period == null || !uniquePeriods.add(period)) {
                throw new IllegalArgumentException("ACT/ACT ICMA reference periods must be non-null and unique");
            }
            if (previous != null && period.startDate().isBefore(previous.endDate())) {
                throw new IllegalArgumentException("ACT/ACT ICMA reference periods must be chronological and non-overlapping");
            }
            previous = period;
        }
    }
}
