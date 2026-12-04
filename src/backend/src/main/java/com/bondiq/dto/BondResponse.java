package com.bondiq.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record BondResponse(
        String bondId,
        String instrumentIdentifier,
        String issuer,
        String currency,
        int termsVersion,
        BigDecimal faceValue,
        BigDecimal couponRateDecimal,
        LocalDate issueDate,
        LocalDate maturityDate,
        int couponFrequency,
        String dayCountConvention,
        String businessDayConvention,
        BigDecimal redemptionAmount,
        String principalRepaymentType,
        boolean zeroCoupon,
        Instant termsRecordedAt) {
}
