package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Eurobond 30E/360: caps day 31 at 30 on both dates and leaves February unchanged. */
public final class ThirtyE360EurobondDayCount extends AbstractDayCountConvention {

    @Override
    public String name() {
        return "30E/360 Eurobond";
    }

    @Override
    protected BigDecimal calculateYearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        int startDay = Math.min(startDate.getDayOfMonth(), 30);
        int endDay = Math.min(endDate.getDayOfMonth(), 30);
        return thirty360Fraction(startDay, endDay, startDate, endDate);
    }
}
