package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Actual elapsed days divided by a fixed 360-day year. */
public final class Act360DayCount extends AbstractDayCountConvention {

    @Override
    public String name() {
        return "ACT/360";
    }

    @Override
    protected BigDecimal calculateYearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        return actualDaysOver(startDate, endDate, 360);
    }
}
