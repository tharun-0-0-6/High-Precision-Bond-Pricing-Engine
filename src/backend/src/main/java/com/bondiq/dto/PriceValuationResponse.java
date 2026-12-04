package com.bondiq.dto;

import java.math.BigDecimal;

public record PriceValuationResponse(
        ValuationResponse valuation,
        BigDecimal dirtyPriceAmount,
        BigDecimal cleanPriceAmount,
        BigDecimal accruedInterestAmount) {
}
