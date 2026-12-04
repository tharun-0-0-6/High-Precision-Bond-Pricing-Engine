package com.bondiq.dto;

import com.bondiq.calculation.schedule.CouponAmountMethod;
import com.bondiq.calculation.schedule.ScheduleGenerationDirection;
import com.bondiq.calculation.schedule.StubType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record ScheduleOptionsRequest(
        ScheduleGenerationDirection generationDirection,
        LocalDate firstCouponDate,
        LocalDate lastCouponDate,
        StubType firstStubType,
        StubType finalStubType,
        Boolean endOfMonth,
        CouponAmountMethod couponAmountMethod,
        List<@NotNull LocalDate> holidays,
        LocalDate tradeDate,
        @Min(0) Integer settlementLagBusinessDays) {

    public ScheduleOptionsRequest {
        holidays = holidays == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(holidays));
    }

    public ScheduleOptionsRequest() {
        this(null, null, null, null, null, null, null, List.of(), null, 0);
    }
}
