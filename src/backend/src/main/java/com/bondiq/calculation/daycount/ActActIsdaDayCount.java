package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Splits the interval at calendar-year boundaries and applies each year's actual length. */
public final class ActActIsdaDayCount extends AbstractDayCountConvention {

    @Override
    public String name() {
        return "ACT/ACT ISDA";
    }

    @Override
    protected BigDecimal calculateYearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context) {
        BigDecimal result = BigDecimal.ZERO;
        LocalDate cursor = startDate;
        while (cursor.isBefore(endDate)) {
            LocalDate segmentEnd = cursor.getYear() == endDate.getYear()
                    ? endDate
                    : LocalDate.of(cursor.getYear() + 1, 1, 1);
            long daysInSegment = ChronoUnit.DAYS.between(cursor, segmentEnd);
            result = result.add(BigDecimal.valueOf(daysInSegment)
                    .divide(BigDecimal.valueOf(cursor.isLeapYear() ? 366 : 365),
                            DayCountContext.DECIMAL_MATH_CONTEXT));
            cursor = segmentEnd;
        }
        return result;
    }
}
