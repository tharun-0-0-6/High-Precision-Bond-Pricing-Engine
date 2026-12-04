package com.bondiq.calculation.pricing;

import com.bondiq.calculation.schedule.ScheduledCashFlow;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public final class BondRiskAnalytics {

    private static final MathContext CALCULATION_CONTEXT = MathContext.DECIMAL128;
    private static final int RESULT_SCALE = 8;
    private static final RoundingMode RESULT_ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    public static final BigDecimal DEFAULT_DERIVATIVE_STEP = new BigDecimal("0.0001");

    private final BondPricingEngine pricingEngine;

    public BondRiskAnalytics() {
        this(new BondPricingEngine());
    }

    public BondRiskAnalytics(BondPricingEngine pricingEngine) {
        if (pricingEngine == null) {
            throw new IllegalArgumentException("Pricing engine is required");
        }
        this.pricingEngine = pricingEngine;
    }

    public BondRiskMetrics calculate(BondPricingRequest request) {
        BondPricingResult pricing = pricingEngine.price(request);
        BigDecimal presentValue = totalPresentValue(pricing);
        BigDecimal macaulayDuration = macaulayDuration(pricing, presentValue);
        BigDecimal convexity;
        BigDecimal modifiedDuration;

        if (request.yieldConvention().compoundingMethod() == YieldCompoundingMethod.CONTINUOUS) {
            modifiedDuration = macaulayDuration;
            convexity = weightedTimeSquared(pricing, presentValue);
        } else {
            BigDecimal compoundingBase = periodicCompoundingBase(request);
            modifiedDuration = macaulayDuration.divide(compoundingBase, CALCULATION_CONTEXT);
            convexity = periodicConvexity(pricing, presentValue, compoundingBase,
                    request.yieldConvention().frequencyPerYear());
        }

        return metrics(pricing, macaulayDuration, modifiedDuration, convexity);
    }

    public BondRiskMetrics calculateWithFiniteDifferences(BondPricingRequest request) {
        return calculateWithFiniteDifferences(request, DEFAULT_DERIVATIVE_STEP);
    }

    public BondRiskMetrics calculateWithFiniteDifferences(
            BondPricingRequest request,
            BigDecimal stepSize) {
        if (request == null || stepSize == null || stepSize.signum() <= 0) {
            throw new IllegalArgumentException("Pricing request and positive derivative step are required");
        }
        BondPricingResult base = pricingEngine.price(request);
        BigDecimal basePrice = totalPresentValue(base);
        if (basePrice.signum() <= 0) {
            throw new IllegalArgumentException("Risk metrics require a positive dirty price");
        }
        BondPricingResult lower = pricingEngine.price(withYield(
                request, request.annualYield().subtract(stepSize)));
        BondPricingResult upper = pricingEngine.price(withYield(
                request, request.annualYield().add(stepSize)));
        BigDecimal lowerPrice = totalPresentValue(lower);
        BigDecimal upperPrice = totalPresentValue(upper);
        BigDecimal firstDerivative = upperPrice
                .subtract(lowerPrice)
                .divide(stepSize.multiply(TWO), CALCULATION_CONTEXT);
        BigDecimal secondDerivative = upperPrice
                .subtract(basePrice.multiply(TWO))
                .add(lowerPrice)
                .divide(stepSize.multiply(stepSize), CALCULATION_CONTEXT);
        BigDecimal macaulayDuration = macaulayDuration(base, basePrice);
        BigDecimal modifiedDuration = firstDerivative.negate()
                .divide(basePrice, CALCULATION_CONTEXT);
        BigDecimal convexity = secondDerivative.divide(basePrice, CALCULATION_CONTEXT);
        return metrics(base, macaulayDuration, modifiedDuration, convexity);
    }

    public PriceSensitivityResult calculatePriceSensitivity(
            BondPricingRequest request,
            BigDecimal yieldChange) {
        if (request == null || yieldChange == null) {
            throw new IllegalArgumentException("Pricing request and yield change are required");
        }
        BondRiskMetrics risk = calculate(request);
        if (risk.dirtyPriceAmount().signum() <= 0) {
            throw new IllegalArgumentException("Price sensitivity requires a positive rounded dirty price");
        }
        BigDecimal approximateRelativeChange = risk.modifiedDuration().multiply(yieldChange, CALCULATION_CONTEXT)
                .negate()
                .add(risk.convexity().multiply(yieldChange.multiply(yieldChange, CALCULATION_CONTEXT),
                        CALCULATION_CONTEXT).divide(TWO, CALCULATION_CONTEXT), CALCULATION_CONTEXT);
        BondPricingResult repriced = pricingEngine.price(withYield(
                request, request.annualYield().add(yieldChange)));
        BigDecimal actualChangeAmount = repriced.dirtyPriceAmount().subtract(risk.dirtyPriceAmount());
        BigDecimal actualChangePer100 = repriced.dirtyPricePer100().subtract(risk.dirtyPricePer100());
        BigDecimal approximateChangeAmount = risk.dirtyPriceAmount()
                .multiply(approximateRelativeChange, CALCULATION_CONTEXT);
        BigDecimal approximateChangePer100 = risk.dirtyPricePer100()
                .multiply(approximateRelativeChange, CALCULATION_CONTEXT);
        BigDecimal actualRelativeChange = actualChangeAmount.divide(
                risk.dirtyPriceAmount(), CALCULATION_CONTEXT);
        return new PriceSensitivityResult(yieldChange, risk.dirtyPriceAmount(), risk.dirtyPricePer100(),
                round(approximateRelativeChange), round(actualRelativeChange),
                round(approximateChangeAmount), actualChangeAmount,
                round(approximateChangePer100), actualChangePer100);
    }

    private BigDecimal totalPresentValue(BondPricingResult pricing) {
        BigDecimal total = BigDecimal.ZERO;
        for (DiscountedCashFlow cashFlow : pricing.discountedCashFlows()) {
            total = total.add(cashFlow.presentValue(), CALCULATION_CONTEXT);
        }
        if (total.signum() <= 0) {
            throw new IllegalArgumentException("Risk metrics require positive discounted cash flows");
        }
        return total;
    }

    private BigDecimal macaulayDuration(BondPricingResult pricing, BigDecimal presentValue) {
        BigDecimal weightedTime = BigDecimal.ZERO;
        for (DiscountedCashFlow cashFlow : pricing.discountedCashFlows()) {
            weightedTime = weightedTime.add(
                    cashFlow.presentValue().multiply(cashFlow.timeToPayment(), CALCULATION_CONTEXT),
                    CALCULATION_CONTEXT);
        }
        return weightedTime.divide(presentValue, CALCULATION_CONTEXT);
    }

    private BigDecimal periodicConvexity(
            BondPricingResult pricing,
            BigDecimal presentValue,
            BigDecimal compoundingBase,
            int frequencyPerYear) {
        BigDecimal frequency = BigDecimal.valueOf(frequencyPerYear);
        BigDecimal periodAdjustment = ONE.divide(frequency, CALCULATION_CONTEXT);
        BigDecimal weightedConvexity = BigDecimal.ZERO;
        for (DiscountedCashFlow cashFlow : pricing.discountedCashFlows()) {
            BigDecimal time = cashFlow.timeToPayment();
            BigDecimal timeTerm = time.multiply(time.add(periodAdjustment), CALCULATION_CONTEXT);
            weightedConvexity = weightedConvexity.add(
                    cashFlow.presentValue().multiply(timeTerm, CALCULATION_CONTEXT),
                    CALCULATION_CONTEXT);
        }
        return weightedConvexity.divide(presentValue, CALCULATION_CONTEXT)
                .divide(compoundingBase.multiply(compoundingBase, CALCULATION_CONTEXT), CALCULATION_CONTEXT);
    }

    private BigDecimal weightedTimeSquared(BondPricingResult pricing, BigDecimal presentValue) {
        BigDecimal weighted = BigDecimal.ZERO;
        for (DiscountedCashFlow cashFlow : pricing.discountedCashFlows()) {
            BigDecimal time = cashFlow.timeToPayment();
            weighted = weighted.add(cashFlow.presentValue().multiply(
                    time.multiply(time, CALCULATION_CONTEXT), CALCULATION_CONTEXT), CALCULATION_CONTEXT);
        }
        return weighted.divide(presentValue, CALCULATION_CONTEXT);
    }

    private BigDecimal periodicCompoundingBase(BondPricingRequest request) {
        int frequency = request.yieldConvention().frequencyPerYear();
        BigDecimal base = ONE.add(request.annualYield().divide(
                BigDecimal.valueOf(frequency), CALCULATION_CONTEXT), CALCULATION_CONTEXT);
        if (base.signum() <= 0) {
            throw new IllegalArgumentException("Periodic compounding base must be positive");
        }
        return base;
    }

    private BondPricingRequest withYield(BondPricingRequest request, BigDecimal annualYield) {
        return new BondPricingRequest(request.bondTerms(), request.cashFlowSchedule(), request.settlementDate(),
                annualYield, request.yieldConvention(), request.endOfMonthConvention());
    }

    private BondRiskMetrics metrics(
            BondPricingResult pricing,
            BigDecimal macaulayDuration,
            BigDecimal modifiedDuration,
            BigDecimal convexity) {
        return new BondRiskMetrics(round(macaulayDuration), round(modifiedDuration), round(convexity),
                pricing.dirtyPriceAmount(), pricing.dirtyPricePer100());
    }

    private BigDecimal round(BigDecimal value) {
        return value.setScale(RESULT_SCALE, RESULT_ROUNDING);
    }
}
