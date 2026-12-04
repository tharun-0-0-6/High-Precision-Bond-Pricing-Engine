package com.bondiq.calculation.schedule;

import com.bondiq.calculation.daycount.ReferenceCouponPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ScheduledCashFlow(
        int periodNumber,
        LocalDate accrualStartDate,
        LocalDate accrualEndDate,
        LocalDate unadjustedPaymentDate,
        LocalDate adjustedPaymentDate,
        List<ReferenceCouponPeriod> referencePeriods,
        BigDecimal yearFraction,
        BigDecimal couponAmount,
        BigDecimal principalAmount,
        BigDecimal totalCashFlow) {

    public ScheduledCashFlow {
        if (periodNumber < 1 || accrualStartDate == null || accrualEndDate == null
                || unadjustedPaymentDate == null || adjustedPaymentDate == null
                || yearFraction == null || couponAmount == null || principalAmount == null
                || totalCashFlow == null) {
            throw new IllegalArgumentException("Cash-flow fields must be complete");
        }
        if (!accrualStartDate.isBefore(accrualEndDate) || yearFraction.signum() < 0
                || couponAmount.signum() < 0 || principalAmount.signum() < 0) {
            throw new IllegalArgumentException("Cash-flow dates and amounts are invalid");
        }
        if (couponAmount.add(principalAmount).compareTo(totalCashFlow) != 0) {
            throw new IllegalArgumentException("Total cash flow must equal coupon plus principal");
        }
        referencePeriods = referencePeriods == null ? List.of() : List.copyOf(referencePeriods);
    }
}
