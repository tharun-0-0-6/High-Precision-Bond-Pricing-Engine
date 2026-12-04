package com.bondiq.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record RiskValuationRequest(
        @Valid @NotNull ValuationInputsRequest valuation,
        @NotNull BigDecimal annualYieldDecimal,
        BigDecimal yieldChange,
        @Positive BigDecimal derivativeStep) {
}
