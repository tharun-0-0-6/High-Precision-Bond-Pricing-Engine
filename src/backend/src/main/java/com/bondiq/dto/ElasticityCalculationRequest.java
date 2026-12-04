package com.bondiq.dto;

public record ElasticityCalculationRequest(ElasticityCalculationMode mode, String seriesId) {

    public ElasticityCalculationRequest {
        if (mode == null) {
            mode = ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS;
        }
        if (seriesId != null) {
            seriesId = seriesId.trim();
            if (seriesId.isEmpty()) {
                throw new IllegalArgumentException("seriesId must not be blank when provided");
            }
        }
    }

    public ElasticityCalculationRequest() {
        this(null, null);
    }
}
