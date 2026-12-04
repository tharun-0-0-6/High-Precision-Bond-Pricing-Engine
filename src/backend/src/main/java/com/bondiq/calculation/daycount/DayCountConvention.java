package com.bondiq.calculation.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface DayCountConvention {

    String name();

    BigDecimal yearFraction(LocalDate startDate, LocalDate endDate, DayCountContext context);

    default BigDecimal yearFraction(LocalDate startDate, LocalDate endDate) {
        return yearFraction(startDate, endDate, DayCountContext.none());
    }
}
