package com.bondiq.dto;

import com.bondiq.calculation.pricing.YieldCompoundingMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ValuationInputsRequest(
        @NotBlank @Size(max = 64) String bondId,
        @Min(1) Integer termsVersion,
        @NotNull LocalDate valuationDate,
        @NotNull LocalDate settlementDate,
        @NotNull YieldCompoundingMethod yieldCompounding,
        @Min(1) int yieldFrequencyPerYear,
        @NotBlank String yieldTimeDayCountConvention,
        @Valid DayCountContextRequest yieldTimeDayCountContext,
        @Valid ScheduleOptionsRequest scheduleOptions,
        @Positive Long marketObservationId) {
}
