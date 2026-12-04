package com.bondiq.dto;

import com.bondiq.calculation.pricing.YtmConvergenceStatus;

import java.math.BigDecimal;

public record YtmValuationResponse(
        YtmConvergenceStatus status,
        BigDecimal annualYieldDecimal,
        String quoteUnit,
        BigDecimal targetDirtyPrice,
        BigDecimal modelDirtyPrice,
        BigDecimal pricingError,
        int iterations,
        ValuationResponse valuation) {
}
