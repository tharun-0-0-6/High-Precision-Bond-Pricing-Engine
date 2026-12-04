package com.bondiq.calculation.pricing;

import java.math.BigDecimal;
import java.util.Optional;

public record YieldToMaturityResult(
        YtmConvergenceStatus status,
        Optional<BigDecimal> annualYield,
        PriceQuoteUnit quoteUnit,
        BigDecimal targetDirtyPrice,
        Optional<BigDecimal> modelDirtyPrice,
        Optional<BigDecimal> pricingError,
        int iterations) {

    public YieldToMaturityResult {
        if (status == null || annualYield == null || quoteUnit == null || targetDirtyPrice == null
                || modelDirtyPrice == null || pricingError == null || iterations < 0) {
            throw new IllegalArgumentException("Yield-to-maturity result values are invalid");
        }
        if ((status == YtmConvergenceStatus.CONVERGED) != annualYield.isPresent()) {
            throw new IllegalArgumentException("A yield is present only for a converged result");
        }
        if (status == YtmConvergenceStatus.CONVERGED
                && (modelDirtyPrice.isEmpty() || pricingError.isEmpty())) {
            throw new IllegalArgumentException("A converged result must include its model price and error");
        }
    }
}
