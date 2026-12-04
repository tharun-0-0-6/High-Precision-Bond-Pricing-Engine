package com.bondiq.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ElasticityPairRequest(
        @NotBlank String instrumentIdentifier,
        @NotNull LocalDate initialObservationDate,
        @NotNull LocalDate newObservationDate,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "must be greater than zero")
        BigDecimal initialPrice,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "must be greater than zero")
        BigDecimal newPrice,
        @NotNull @DecimalMin("0") BigDecimal initialQuantity,
        @NotNull @DecimalMin("0") BigDecimal newQuantity,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotBlank String quantityUnit,
        String dataSource) {
}
