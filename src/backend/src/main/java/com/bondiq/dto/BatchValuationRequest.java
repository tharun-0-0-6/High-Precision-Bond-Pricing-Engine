package com.bondiq.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record BatchValuationRequest(
        @NotEmpty List<@Valid PriceValuationRequest> valuations) {
}
