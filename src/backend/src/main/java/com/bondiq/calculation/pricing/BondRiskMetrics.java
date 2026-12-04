package com.bondiq.calculation.pricing;

import java.math.BigDecimal;

public record BondRiskMetrics(
        BigDecimal macaulayDuration,
        BigDecimal modifiedDuration,
        BigDecimal convexity,
        BigDecimal dirtyPriceAmount,
        BigDecimal dirtyPricePer100) {

    public BondRiskMetrics {
        if (macaulayDuration == null || modifiedDuration == null || convexity == null
                || dirtyPriceAmount == null || dirtyPricePer100 == null) {
            throw new IllegalArgumentException("Bond risk metrics must be complete");
        }
    }
}
