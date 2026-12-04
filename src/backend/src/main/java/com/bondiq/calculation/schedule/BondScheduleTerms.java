package com.bondiq.calculation.schedule;

import com.bondiq.calculation.daycount.DayCountConvention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

public record BondScheduleTerms(
        BigDecimal faceValue,
        BigDecimal annualCouponRate,
        LocalDate issueDate,
        LocalDate maturityDate,
        int couponFrequency,
        DayCountConvention dayCountConvention,
        BusinessDayConvention businessDayConvention,
        BigDecimal redemptionAmount) {

    private static final Set<Integer> SUPPORTED_FREQUENCIES = Set.of(1, 2, 4, 12);

    public BondScheduleTerms {
        if (faceValue == null || annualCouponRate == null || redemptionAmount == null
                || issueDate == null || maturityDate == null || dayCountConvention == null
                || businessDayConvention == null) {
            throw new IllegalArgumentException("Bond schedule terms must be complete");
        }
        if (faceValue.signum() <= 0 || annualCouponRate.signum() < 0 || redemptionAmount.signum() <= 0) {
            throw new IllegalArgumentException("Face value and redemption must be positive; coupon rate must not be negative");
        }
        if (!issueDate.isBefore(maturityDate)) {
            throw new IllegalArgumentException("Issue date must be before maturity date");
        }
        if (!SUPPORTED_FREQUENCIES.contains(couponFrequency)) {
            throw new IllegalArgumentException("Coupon frequency must be one of 1, 2, 4, or 12");
        }
    }
}
