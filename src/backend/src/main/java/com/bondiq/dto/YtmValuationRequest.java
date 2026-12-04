package com.bondiq.dto;

import com.bondiq.calculation.pricing.MarketPriceType;
import com.bondiq.calculation.pricing.PriceQuoteUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record YtmValuationRequest(
        @Valid @NotNull ValuationInputsRequest valuation,
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal observedMarketPrice,
        @NotNull MarketPriceType marketPriceType,
        @NotNull PriceQuoteUnit quoteUnit,
        @NotNull BigDecimal lowerYieldBound,
        @NotNull BigDecimal upperYieldBound,
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal priceTolerance,
        @Min(1) @Max(10000) int maxIterations) {
}
