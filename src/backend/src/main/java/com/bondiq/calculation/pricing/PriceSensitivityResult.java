package com.bondiq.calculation.pricing;

import java.math.BigDecimal;

public record PriceSensitivityResult(
        BigDecimal yieldChange,
        BigDecimal basePriceAmount,
        BigDecimal basePricePer100,
        BigDecimal approximateRelativeChange,
        BigDecimal actualRelativeChange,
        BigDecimal approximateChangeAmount,
        BigDecimal actualChangeAmount,
        BigDecimal approximateChangePer100,
        BigDecimal actualChangePer100) {

    public PriceSensitivityResult {
        if (yieldChange == null || basePriceAmount == null || basePricePer100 == null
                || approximateRelativeChange == null || actualRelativeChange == null
                || approximateChangeAmount == null || actualChangeAmount == null
                || approximateChangePer100 == null || actualChangePer100 == null) {
            throw new IllegalArgumentException("Price sensitivity values must be complete");
        }
    }
}
