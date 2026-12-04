package com.bondiq.calculation.pricing;

import com.bondiq.calculation.schedule.ScheduledCashFlow;

import java.math.BigDecimal;

public record DiscountedCashFlow(
        ScheduledCashFlow scheduledCashFlow,
        BigDecimal timeToPayment,
        BigDecimal discountFactor,
        BigDecimal presentValue) {

    public DiscountedCashFlow {
        if (scheduledCashFlow == null || timeToPayment == null
                || discountFactor == null || presentValue == null) {
            throw new IllegalArgumentException("Discounted cash-flow values are required");
        }
        if (timeToPayment.signum() < 0 || discountFactor.signum() < 0 || presentValue.signum() < 0) {
            throw new IllegalArgumentException("Discounted cash-flow values must not be negative");
        }
    }
}
