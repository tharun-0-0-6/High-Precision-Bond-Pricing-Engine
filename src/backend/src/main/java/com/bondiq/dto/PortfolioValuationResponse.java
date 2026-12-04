package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PortfolioValuationResponse(
        Long portfolioId,
        String baseCurrency,
        LocalDate asOfDate,
        BigDecimal totalMarketValue,
        BigDecimal portfolioModifiedDuration,
        List<PortfolioPositionValuationResponse> positions) {
}
