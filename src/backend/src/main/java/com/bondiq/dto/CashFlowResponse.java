package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CashFlowResponse(
        Long id,
        String bondId,
        int termsVersion,
        int periodNumber,
        LocalDate accrualStartDate,
        LocalDate accrualEndDate,
        LocalDate unadjustedPaymentDate,
        LocalDate paymentDate,
        BigDecimal yearFraction,
        BigDecimal couponAmount,
        BigDecimal principalAmount,
        BigDecimal totalAmount,
        String currency) {
}
