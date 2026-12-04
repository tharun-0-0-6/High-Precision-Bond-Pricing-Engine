package com.bondiq.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BondRequest(
        @NotBlank @Size(max = 64) String bondId,
        @NotBlank @Size(max = 64) String instrumentIdentifier,
        @NotBlank @Size(max = 160) String issuer,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal faceValue,
        @NotNull @DecimalMin("0") BigDecimal couponRateDecimal,
        @NotNull LocalDate issueDate,
        @NotNull LocalDate maturityDate,
        @Min(1) int couponFrequency,
        @NotBlank @Size(max = 40) String dayCountConvention,
        @NotBlank @Size(max = 40) String businessDayConvention,
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal redemptionAmount,
        @Size(max = 32) String principalRepaymentType,
        Boolean zeroCoupon) {
}
