package com.bondiq.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PortfolioHoldingRequest(
        @NotBlank @Size(max = 64) String bondId,
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal faceValueHeld) {
}
