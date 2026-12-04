package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ValuationResponse(
        Long valuationId,
        String bondId,
        int termsVersion,
        Long marketObservationId,
        LocalDate valuationDate,
        LocalDate settlementDate,
        BigDecimal annualYieldDecimal,
        BigDecimal cleanPricePer100,
        BigDecimal dirtyPricePer100,
        BigDecimal accruedInterestPer100,
        String currency,
        Instant createdAt) {
}
