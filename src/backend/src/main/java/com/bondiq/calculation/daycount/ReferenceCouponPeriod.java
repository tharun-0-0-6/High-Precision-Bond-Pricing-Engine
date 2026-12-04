package com.bondiq.calculation.daycount;

import java.time.LocalDate;

public record ReferenceCouponPeriod(LocalDate startDate, LocalDate endDate) {

    public ReferenceCouponPeriod {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Reference coupon period dates are required");
        }
        if (!startDate.isBefore(endDate)) {
            throw new IllegalArgumentException("Reference coupon period end must be after its start");
        }
    }
}
