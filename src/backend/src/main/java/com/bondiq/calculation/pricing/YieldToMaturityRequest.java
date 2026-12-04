package com.bondiq.calculation.pricing;

import java.math.BigDecimal;

public record YieldToMaturityRequest(
        BondPricingRequest pricingRequest,
        BigDecimal observedMarketPrice,
        MarketPriceType marketPriceType,
        PriceQuoteUnit quoteUnit,
        BigDecimal lowerYieldBound,
        BigDecimal upperYieldBound,
        BigDecimal priceTolerance,
        int maxIterations) {

    public YieldToMaturityRequest {
        if (pricingRequest == null || observedMarketPrice == null || marketPriceType == null
                || quoteUnit == null || lowerYieldBound == null || upperYieldBound == null
                || priceTolerance == null) {
            throw new IllegalArgumentException("Yield-to-maturity inputs must be complete");
        }
        if (observedMarketPrice.signum() <= 0 || priceTolerance.signum() <= 0) {
            throw new IllegalArgumentException("Market price and price tolerance must be positive");
        }
        if (lowerYieldBound.compareTo(upperYieldBound) >= 0) {
            throw new IllegalArgumentException("Lower yield bound must be less than upper yield bound");
        }
        if (maxIterations < 1) {
            throw new IllegalArgumentException("Maximum iterations must be positive");
        }
    }
}
