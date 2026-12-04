package com.bondiq.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PriceValuationRequest(
        @Valid @NotNull ValuationInputsRequest valuation,
        @NotNull BigDecimal annualYieldDecimal) {
}
