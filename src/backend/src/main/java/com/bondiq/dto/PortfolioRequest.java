package com.bondiq.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record PortfolioRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String baseCurrency,
        @Size(max = 255) String description,
        List<@NotNull @Valid PortfolioHoldingRequest> holdings) {

    public PortfolioRequest {
        holdings = holdings == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(holdings));
    }

    public PortfolioRequest() {
        this(null, null, null, List.of());
    }
}
