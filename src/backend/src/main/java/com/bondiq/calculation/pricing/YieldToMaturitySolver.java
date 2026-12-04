package com.bondiq.calculation.pricing;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Optional;

public final class YieldToMaturitySolver {

    private static final MathContext CALCULATION_CONTEXT = MathContext.DECIMAL128;
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private final BondPricingEngine pricingEngine;

    public YieldToMaturitySolver() {
        this(new BondPricingEngine());
    }

    public YieldToMaturitySolver(BondPricingEngine pricingEngine) {
        if (pricingEngine == null) {
            throw new IllegalArgumentException("Pricing engine is required");
        }
        this.pricingEngine = pricingEngine;
    }

    public YieldToMaturityResult solve(YieldToMaturityRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Yield-to-maturity request is required");
        }

        BigDecimal targetDirtyPrice = targetDirtyPrice(request);
        PriceEvaluation lower = evaluate(request, request.lowerYieldBound(), targetDirtyPrice);
        if (withinTolerance(lower.pricingError(), request.priceTolerance())) {
            return converged(request.lowerYieldBound(), request.quoteUnit(), targetDirtyPrice, lower, 0);
        }
        PriceEvaluation upper = evaluate(request, request.upperYieldBound(), targetDirtyPrice);
        if (withinTolerance(upper.pricingError(), request.priceTolerance())) {
            return converged(request.upperYieldBound(), request.quoteUnit(), targetDirtyPrice, upper, 0);
        }
        if (lower.pricingError().signum() == upper.pricingError().signum()) {
            PriceEvaluation closestBound = lower.pricingError().abs().compareTo(upper.pricingError().abs()) <= 0
                    ? lower
                    : upper;
            return new YieldToMaturityResult(YtmConvergenceStatus.NOT_BRACKETED, Optional.empty(),
                    request.quoteUnit(), targetDirtyPrice, Optional.of(closestBound.modelPrice()),
                    Optional.of(closestBound.pricingError()), 0);
        }

        BigDecimal lowYield = request.lowerYieldBound();
        BigDecimal highYield = request.upperYieldBound();
        PriceEvaluation midpointEvaluation = lower;
        BigDecimal midpointYield = lowYield;
        for (int iteration = 1; iteration <= request.maxIterations(); iteration++) {
            midpointYield = lowYield.add(highYield).divide(TWO, CALCULATION_CONTEXT);
            midpointEvaluation = evaluate(request, midpointYield, targetDirtyPrice);
            if (withinTolerance(midpointEvaluation.pricingError(), request.priceTolerance())) {
                return converged(midpointYield, request.quoteUnit(), targetDirtyPrice, midpointEvaluation, iteration);
            }

            if (midpointEvaluation.pricingError().signum() == lower.pricingError().signum()) {
                lowYield = midpointYield;
                lower = midpointEvaluation;
            } else {
                highYield = midpointYield;
            }
        }

        return new YieldToMaturityResult(YtmConvergenceStatus.MAX_ITERATIONS, Optional.empty(),
                request.quoteUnit(), targetDirtyPrice, Optional.of(midpointEvaluation.modelPrice()),
                Optional.of(midpointEvaluation.pricingError()), request.maxIterations());
    }

    private BigDecimal targetDirtyPrice(YieldToMaturityRequest request) {
        if (request.marketPriceType() == MarketPriceType.DIRTY) {
            return request.observedMarketPrice();
        }
        BondPricingResult current = pricingEngine.price(request.pricingRequest());
        BigDecimal accruedInterest = request.quoteUnit() == PriceQuoteUnit.CURRENCY_AMOUNT
                ? current.accruedInterestAmount()
                : current.accruedInterestPer100();
        return request.observedMarketPrice().add(accruedInterest);
    }

    private PriceEvaluation evaluate(
            YieldToMaturityRequest request,
            BigDecimal annualYield,
            BigDecimal targetDirtyPrice) {
        BondPricingRequest base = request.pricingRequest();
        BondPricingRequest repricedRequest = new BondPricingRequest(base.bondTerms(),
                base.cashFlowSchedule(), base.settlementDate(), annualYield,
                base.yieldConvention(), base.endOfMonthConvention());
        BondPricingResult result = pricingEngine.price(repricedRequest);
        BigDecimal modelPrice = request.quoteUnit() == PriceQuoteUnit.CURRENCY_AMOUNT
                ? result.dirtyPriceAmount()
                : result.dirtyPricePer100();
        return new PriceEvaluation(modelPrice, modelPrice.subtract(targetDirtyPrice));
    }

    private boolean withinTolerance(BigDecimal error, BigDecimal tolerance) {
        return error.abs().compareTo(tolerance) <= 0;
    }

    private YieldToMaturityResult converged(
            BigDecimal annualYield,
            PriceQuoteUnit quoteUnit,
            BigDecimal targetDirtyPrice,
            PriceEvaluation evaluation,
            int iterations) {
        return new YieldToMaturityResult(YtmConvergenceStatus.CONVERGED, Optional.of(annualYield),
                quoteUnit, targetDirtyPrice, Optional.of(evaluation.modelPrice()),
                Optional.of(evaluation.pricingError()), iterations);
    }

    private record PriceEvaluation(BigDecimal modelPrice, BigDecimal pricingError) {
    }
}
