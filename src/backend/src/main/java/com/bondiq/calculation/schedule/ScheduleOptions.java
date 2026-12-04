package com.bondiq.calculation.schedule;

import java.time.LocalDate;

public record ScheduleOptions(
        ScheduleGenerationDirection generationDirection,
        LocalDate firstCouponDate,
        LocalDate lastCouponDate,
        StubType firstStubType,
        StubType finalStubType,
        boolean endOfMonth,
        CouponAmountMethod couponAmountMethod,
        HolidayCalendar holidayCalendar,
        LocalDate tradeDate,
        int settlementLagBusinessDays) {

    public ScheduleOptions {
        if (generationDirection == null || firstStubType == null || finalStubType == null
                || couponAmountMethod == null || holidayCalendar == null) {
            throw new IllegalArgumentException("Schedule options must be complete");
        }
        if (settlementLagBusinessDays < 0) {
            throw new IllegalArgumentException("Settlement lag must not be negative");
        }
        if (tradeDate == null && settlementLagBusinessDays > 0) {
            throw new IllegalArgumentException("A trade date is required when settlement lag is non-zero");
        }
        if (firstCouponDate != null && lastCouponDate != null
                && !firstCouponDate.isBefore(lastCouponDate)) {
            throw new IllegalArgumentException("First coupon date must be before last coupon date");
        }
    }

    public static ScheduleOptions defaults() {
        return new ScheduleOptions(ScheduleGenerationDirection.FORWARD, null, null,
                StubType.SHORT, StubType.SHORT, false, CouponAmountMethod.DAY_COUNT_BASED,
                HolidayCalendar.weekendsOnly(), null, 0);
    }
}
