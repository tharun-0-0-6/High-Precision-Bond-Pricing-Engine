package com.bondiq.dto;

import java.math.BigDecimal;

public record PortfolioHoldingResponse(
        String bondId,
        String instrumentIdentifier,
        BigDecimal faceValueHeld,
        String currency) {
}
