package com.bondiq.dto;

import java.util.List;

public record ElasticityCalculationResponse(
        ElasticityCalculationMode mode,
        List<ElasticityPairResult> results) {

    public ElasticityCalculationResponse {
        results = List.copyOf(results);
    }
}
