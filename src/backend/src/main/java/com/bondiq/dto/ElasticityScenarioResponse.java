package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ElasticityScenarioResponse(
        String instrumentIdentifier,
        LocalDate initialObservationDate,
        LocalDate newObservationDate,
        BigDecimal initialPrice,
        BigDecimal newPrice,
        BigDecimal initialQuantity,
        BigDecimal newQuantity,
        BigDecimal midpointPriceChangePct,
        BigDecimal midpointQuantityChangePct,
        BigDecimal priceElasticity,
        ElasticityInterpretation interpretation,
        String currency,
        String quantityUnit,
        String dataSource,
        ElasticityScenarioMode mode,
        String resultLabel) {
}
