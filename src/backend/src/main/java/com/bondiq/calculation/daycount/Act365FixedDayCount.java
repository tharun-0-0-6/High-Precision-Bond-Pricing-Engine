package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Actual elapsed days divided by a fixed 365-day year, including leap-year intervals. */
public final class Act365FixedDayCount extends AbstractDayCountConvention {

    @Override
    public String name() {
        return "ACT/365 Fixed";
    }

    @Override
    protected BigDecimal calculateYearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        return actualDaysOver(startDate, endDate, 365);
    }
}
