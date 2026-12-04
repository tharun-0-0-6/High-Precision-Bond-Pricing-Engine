package com.bondiq.calculation.pricing;

import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.ScheduledCashFlow;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class BondPricingEngine {

    private static final MathContext CALCULATION_CONTEXT = MathContext.DECIMAL128;
    private static final int RESULT_SCALE = 8;
    private static final RoundingMode RESULT_ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public BondPricingResult price(BondPricingRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Pricing request is required");
        }

        BigDecimal dirtyPrice = BigDecimal.ZERO;
        List<DiscountedCashFlow> discountedCashFlows = new ArrayList<>();
        for (ScheduledCashFlow cashFlow : request.cashFlowSchedule().cashFlows()) {
            if (!cashFlow.adjustedPaymentDate().isAfter(request.settlementDate())) {
                continue;
            }
            BigDecimal timeToPayment = request.yieldConvention().timeDayCountConvention().yearFraction(
                    request.settlementDate(), cashFlow.adjustedPaymentDate(),
                    request.yieldConvention().timeDayCountContext());
            if (timeToPayment.signum() < 0) {
                throw new IllegalArgumentException("Yield-time year fraction must not be negative");
            }
            BigDecimal discountFactor = discountFactor(timeToPayment, request);
            BigDecimal presentValue = cashFlow.totalCashFlow()
                    .multiply(discountFactor, CALCULATION_CONTEXT);
            dirtyPrice = dirtyPrice.add(presentValue, CALCULATION_CONTEXT);
            discountedCashFlows.add(new DiscountedCashFlow(
                    cashFlow, timeToPayment, discountFactor, presentValue));
        }

        BigDecimal dirtyAmount = roundAmount(dirtyPrice);
        BigDecimal accruedAmount = roundAmount(calculateAccruedInterest(request));
        BigDecimal cleanAmount = roundAmount(dirtyAmount.subtract(accruedAmount));
        BigDecimal dirtyPer100 = pricePer100(dirtyAmount, request.bondTerms());
        BigDecimal accruedPer100 = pricePer100(accruedAmount, request.bondTerms());
        BigDecimal cleanPer100 = roundAmount(dirtyPer100.subtract(accruedPer100));
        return new BondPricingResult(dirtyAmount, cleanAmount, accruedAmount,
                dirtyPer100, cleanPer100, accruedPer100, discountedCashFlows);
    }

    private BigDecimal calculateAccruedInterest(BondPricingRequest request) {
        BondScheduleTerms terms = request.bondTerms();
        BigDecimal accruedInterest = BigDecimal.ZERO;
        for (ScheduledCashFlow cashFlow : request.cashFlowSchedule().cashFlows()) {
            if (!cashFlow.adjustedPaymentDate().isAfter(request.settlementDate())
                    || cashFlow.couponAmount().signum() == 0
                    || !request.settlementDate().isAfter(cashFlow.accrualStartDate())) {
                continue;
            }

            LocalDate accruedEndDate = request.settlementDate().isBefore(cashFlow.accrualEndDate())
                    ? request.settlementDate()
                    : cashFlow.accrualEndDate();
            DayCountContext couponDayCountContext = new DayCountContext(
                    terms.couponFrequency(),
                    cashFlow.referencePeriods(),
                    request.endOfMonthConvention(),
                    terms.maturityDate());
            BigDecimal fullCouponYearFraction = cashFlow.yearFraction();
            if (fullCouponYearFraction.signum() <= 0) {
                throw new IllegalArgumentException("Coupon period year fraction must be positive");
            }
            BigDecimal accruedYearFraction = terms.dayCountConvention().yearFraction(
                    cashFlow.accrualStartDate(), accruedEndDate, couponDayCountContext);
            BigDecimal accruedFraction = accruedYearFraction.divide(
                    fullCouponYearFraction, CALCULATION_CONTEXT);
            accruedInterest = accruedInterest.add(
                    cashFlow.couponAmount().multiply(accruedFraction, CALCULATION_CONTEXT),
                    CALCULATION_CONTEXT);
        }
        return accruedInterest;
    }

    private BigDecimal discountFactor(BigDecimal timeToPayment, BondPricingRequest request) {
        double yield = request.annualYield().doubleValue();
        double time = timeToPayment.doubleValue();
        if (!Double.isFinite(yield) || !Double.isFinite(time)) {
            throw new IllegalArgumentException("Yield and time-to-payment must be within the supported numeric range");
        }

        double factor;
        if (request.yieldConvention().compoundingMethod() == YieldCompoundingMethod.CONTINUOUS) {
            factor = Math.exp(-yield * time);
        } else {
            int frequency = request.yieldConvention().frequencyPerYear();
            BigDecimal base = BigDecimal.ONE.add(
                    request.annualYield().divide(BigDecimal.valueOf(frequency), CALCULATION_CONTEXT),
                    CALCULATION_CONTEXT);
            if (base.signum() <= 0) {
                throw new IllegalArgumentException("Periodic compounding base must be positive");
            }
            BigDecimal exponent = timeToPayment.multiply(BigDecimal.valueOf(frequency))
                    .negate();
            factor = Math.pow(base.doubleValue(), exponent.doubleValue());
        }
        if (!Double.isFinite(factor) || factor < 0) {
            throw new IllegalArgumentException("Discount factor is outside the supported numeric range");
        }
        // Java has no BigDecimal fractional-power function; only the dimensionless factor uses double math.
        return BigDecimal.valueOf(factor);
    }

    private BigDecimal pricePer100(BigDecimal amount, BondScheduleTerms terms) {
        return amount.multiply(ONE_HUNDRED, CALCULATION_CONTEXT)
                .divide(terms.faceValue(), CALCULATION_CONTEXT)
                .setScale(RESULT_SCALE, RESULT_ROUNDING);
    }

    private BigDecimal roundAmount(BigDecimal amount) {
        return amount.setScale(RESULT_SCALE, RESULT_ROUNDING);
    }
}
