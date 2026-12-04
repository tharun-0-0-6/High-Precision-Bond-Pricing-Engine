package com.bondiq.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record ReferenceCouponPeriodRequest(
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate) {
}
