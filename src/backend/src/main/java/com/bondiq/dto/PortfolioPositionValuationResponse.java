package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PortfolioPositionValuationResponse(
        String bondId,
        BigDecimal faceValueHeld,
        BigDecimal dirtyPricePer100,
        BigDecimal marketValue,
        String currency,
        Long valuationId,
        LocalDate valuationDate,
        BigDecimal modifiedDuration) {
}
