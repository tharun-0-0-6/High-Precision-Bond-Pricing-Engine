package com.bondiq.dto;

import java.util.List;

public record BatchValuationResponse(
        int requestedCount,
        int successfulCount,
        int rejectedCount,
        List<PriceValuationResponse> valuations,
        List<BatchValuationError> rejected) {

    public record BatchValuationError(int index, String bondId, String detail) {
    }
}
