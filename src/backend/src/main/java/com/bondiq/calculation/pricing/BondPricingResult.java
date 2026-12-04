package com.bondiq.calculation.pricing;

import java.math.BigDecimal;
import java.util.List;

public record BondPricingResult(
        BigDecimal dirtyPriceAmount,
        BigDecimal cleanPriceAmount,
        BigDecimal accruedInterestAmount,
        BigDecimal dirtyPricePer100,
        BigDecimal cleanPricePer100,
        BigDecimal accruedInterestPer100,
        List<DiscountedCashFlow> discountedCashFlows) {

    public BondPricingResult {
        if (dirtyPriceAmount == null || cleanPriceAmount == null || accruedInterestAmount == null
                || dirtyPricePer100 == null || cleanPricePer100 == null || accruedInterestPer100 == null
                || discountedCashFlows == null) {
            throw new IllegalArgumentException("Pricing result values are required");
        }
        discountedCashFlows = List.copyOf(discountedCashFlows);
    }
}
