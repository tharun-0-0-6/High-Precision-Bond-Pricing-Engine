package com.bondiq.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record DayCountContextRequest(
        @Min(1) Integer couponFrequency,
        List<@NotNull @Valid ReferenceCouponPeriodRequest> referenceCouponPeriods,
        Boolean endOfMonthConvention,
        LocalDate terminationDate) {

    public DayCountContextRequest {
        referenceCouponPeriods = referenceCouponPeriods == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(referenceCouponPeriods));
    }

    public DayCountContextRequest() {
        this(null, List.of(), null, null);
    }
}
