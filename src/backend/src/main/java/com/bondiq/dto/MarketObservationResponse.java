package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record MarketObservationResponse(
        Long id,
        String bondId,
        String instrumentIdentifier,
        LocalDate observationDate,
        LocalTime observationTime,
        BigDecimal marketYieldDecimal,
        BigDecimal observedCleanPricePer100,
        String currency,
        String source,
        Instant importedAt,
        String marketDataId,
        LocalDate settlementDate,
        BigDecimal dirtyPricePer100,
        BigDecimal accruedInterestPer100,
        String yieldCompounding,
        Integer yieldFrequencyPerYear,
        String priceBasis,
        String dataStatus) {
}
