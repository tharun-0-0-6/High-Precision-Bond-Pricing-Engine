package com.bondiq.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

public record BondCashFlowRequest(
        @Min(1) Integer termsVersion,
        @Valid ScheduleOptionsRequest scheduleOptions) {
}
