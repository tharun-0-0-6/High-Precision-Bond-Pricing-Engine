package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ElasticityPairResult(
        String seriesId,
        String instrumentOrSegment,
        LocalDate fromObservationDate,
        LocalDate toObservationDate,
        BigDecimal price1,
        BigDecimal price2,
        BigDecimal quantity1,
        BigDecimal quantity2,
        BigDecimal midpointPriceChangePct,
        BigDecimal midpointQuantityChangePct,
        BigDecimal priceElasticity,
        ElasticityInterpretation interpretation,
        String currency,
        String quantityUnit,
        String sourceDataStatus,
        ElasticityCalculationMode calculationMode) {
}
