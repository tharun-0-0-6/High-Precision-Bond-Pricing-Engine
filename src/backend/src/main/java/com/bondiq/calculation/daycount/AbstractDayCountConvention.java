package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public abstract class AbstractDayCountConvention implements DayCountConvention {

    @Override
    public final BigDecimal yearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start and end dates are required");
        }
        if (context == null) {
            throw new IllegalArgumentException("Day-count context must not be null");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date must be on or after start date");
        }
        if (startDate.equals(endDate)) {
            return BigDecimal.ZERO;
        }
        return calculateYearFraction(startDate, endDate, context);
    }

    protected abstract BigDecimal calculateYearFraction(
            LocalDate startDate,
            LocalDate endDate,
            DayCountContext context);

    protected BigDecimal actualDaysOver(LocalDate startDate, LocalDate endDate, int denominator) {
        long days = ChronoUnit.DAYS.between(startDate, endDate);
        return BigDecimal.valueOf(days)
                .divide(BigDecimal.valueOf(denominator), DayCountContext.DECIMAL_MATH_CONTEXT);
    }

    protected BigDecimal thirty360Fraction(int adjustedStartDay, int adjustedEndDay,
                                           LocalDate startDate, LocalDate endDate) {
        long numerator = 360L * (endDate.getYear() - (long) startDate.getYear())
                + 30L * (endDate.getMonthValue() - startDate.getMonthValue())
                + adjustedEndDay - adjustedStartDay;
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(360), DayCountContext.DECIMAL_MATH_CONTEXT);
    }

    protected boolean isLastDayOfFebruary(LocalDate date) {
        return date.getMonthValue() == 2 && date.getDayOfMonth() == date.lengthOfMonth();
    }
}
