package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 30E/360 ISDA: adjusts day 31 and February month-end, except at the supplied
 * termination date when the end date is the last day of February.
 */
public final class ThirtyE360IsdaDayCount extends AbstractDayCountConvention {

    @Override
    public String name() {
        return "30E/360 ISDA";
    }

    @Override
    protected BigDecimal calculateYearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        LocalDate terminationDate = context.terminationDate();
        if (terminationDate != null && endDate.isAfter(terminationDate)) {
            throw new IllegalArgumentException("End date cannot be after the termination date");
        }
        if (terminationDate == null && isLastDayOfFebruary(endDate)) {
            throw new IllegalArgumentException(
                    "30E/360 ISDA requires the termination date when the end date is February month-end");
        }

        int startDay = startDate.getDayOfMonth();
        int endDay = endDate.getDayOfMonth();
        if (startDay == 31 || isLastDayOfFebruary(startDate)) {
            startDay = 30;
        }
        boolean isTerminationDate = endDate.equals(terminationDate);
        if (endDay == 31 || (isLastDayOfFebruary(endDate) && !isTerminationDate)) {
            endDay = 30;
        }
        return thirty360Fraction(startDay, endDay, startDate, endDate);
    }
}
