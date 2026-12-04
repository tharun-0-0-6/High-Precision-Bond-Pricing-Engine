package com.bondiq.service;

import com.bondiq.dto.ScheduleOptionsRequest;
import com.bondiq.calculation.schedule.CouponAmountMethod;
import com.bondiq.calculation.schedule.HolidayCalendar;
import com.bondiq.calculation.schedule.ScheduleGenerationDirection;
import com.bondiq.calculation.schedule.ScheduleOptions;
import com.bondiq.calculation.schedule.StubType;

import java.time.LocalDate;
import java.util.List;

final class ScheduleRequestMapper {

    private ScheduleRequestMapper() {
    }

    static ScheduleOptions toOptions(ScheduleOptionsRequest request, LocalDate fallbackTradeDate) {
        ScheduleOptionsRequest value = request == null ? new ScheduleOptionsRequest() : request;
        LocalDate tradeDate = value.tradeDate() == null ? fallbackTradeDate : value.tradeDate();
        int settlementLag = value.settlementLagBusinessDays() == null
                ? 0
                : value.settlementLagBusinessDays();
        List<LocalDate> holidays = value.holidays();
        return new ScheduleOptions(
                value.generationDirection() == null
                        ? ScheduleGenerationDirection.FORWARD : value.generationDirection(),
                value.firstCouponDate(),
                value.lastCouponDate(),
                value.firstStubType() == null ? StubType.SHORT : value.firstStubType(),
                value.finalStubType() == null ? StubType.SHORT : value.finalStubType(),
                Boolean.TRUE.equals(value.endOfMonth()),
                value.couponAmountMethod() == null
                        ? CouponAmountMethod.DAY_COUNT_BASED : value.couponAmountMethod(),
                HolidayCalendar.of(holidays),
                tradeDate,
                settlementLag);
    }
}
