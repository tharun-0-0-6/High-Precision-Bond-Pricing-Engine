package com.bondiq.dto;

import java.math.BigDecimal;

public record RiskValuationResponse(
        BigDecimal macaulayDuration,
        BigDecimal modifiedDuration,
        BigDecimal convexity,
        BigDecimal dirtyPriceAmount,
        BigDecimal dirtyPricePer100,
        BigDecimal actualRepricedPriceAmount,
        BigDecimal actualRepricedPricePer100,
        BigDecimal derivativeStep,
        BigDecimal yieldChange,
        BigDecimal approximateRelativeChange,
        BigDecimal actualRelativeChange,
        BigDecimal approximateChangeAmount,
        BigDecimal actualChangeAmount,
        BigDecimal approximateChangePer100,
        BigDecimal actualChangePer100) {
}
