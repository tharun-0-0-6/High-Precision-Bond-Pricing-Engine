package com.bondiq.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record MarketObservationRequest(
        @NotBlank @Size(max = 64) String bondId,
        @NotNull LocalDate observationDate,
        LocalTime observationTime,
        LocalDate settlementDate,
        @NotNull BigDecimal marketYieldDecimal,
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal observedCleanPricePer100,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotBlank @Size(max = 120) String source,
        @Size(max = 64) String marketDataId,
        @DecimalMin(value = "0", inclusive = false) BigDecimal dirtyPricePer100,
        BigDecimal accruedInterestPer100,
        @Size(max = 40) String yieldCompounding,
        @Min(1) Integer yieldFrequencyPerYear,
        @Size(max = 40) String priceBasis,
        @Size(max = 80) String dataStatus) {
}
