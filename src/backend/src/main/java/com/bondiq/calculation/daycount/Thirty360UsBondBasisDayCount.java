package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * US 30/360 (Bond Basis): adjusts day 31 and applies February month-end adjustments
 * when the schedule's end-of-month convention is active.
 */
public final class Thirty360UsBondBasisDayCount extends AbstractDayCountConvention {

    @Override
    public String name() {
        return "30/360 US Bond Basis";
    }

    @Override
    protected BigDecimal calculateYearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        int startDay = startDate.getDayOfMonth();
        int endDay = endDate.getDayOfMonth();
        if (context.usesEndOfMonthConvention() && isLastDayOfFebruary(startDate)) {
            if (isLastDayOfFebruary(endDate)) {
                endDay = 30;
            }
            startDay = 30;
        }
        if (startDay == 31) {
            startDay = 30;
        }
        if (endDay == 31 && startDay == 30) {
            endDay = 30;
        }
        return thirty360Fraction(startDay, endDay, startDate, endDate);
    }
}
