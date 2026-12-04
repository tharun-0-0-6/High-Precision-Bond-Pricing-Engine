package com.bondiq.dto;

import java.time.Instant;
import java.util.List;

public record PortfolioResponse(
        Long id,
        String name,
        String baseCurrency,
        String description,
        Instant createdAt,
        List<PortfolioHoldingResponse> holdings) {
}
