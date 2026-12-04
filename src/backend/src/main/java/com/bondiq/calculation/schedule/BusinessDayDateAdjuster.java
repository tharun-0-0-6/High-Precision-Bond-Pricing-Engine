package com.bondiq.calculation.schedule;

import java.time.LocalDate;
import java.time.YearMonth;

public final class BusinessDayDateAdjuster {

    private BusinessDayDateAdjuster() {
    }

    public static LocalDate adjust(
            LocalDate date,
            BusinessDayConvention convention,
            HolidayCalendar calendar) {
        if (date == null || convention == null || calendar == null) {
            throw new IllegalArgumentException("Date, business-day convention, and holiday calendar are required");
        }
        if (convention == BusinessDayConvention.UNADJUSTED || calendar.isBusinessDay(date)) {
            return date;
        }
        return switch (convention) {
            case FOLLOWING -> following(date, calendar);
            case MODIFIED_FOLLOWING -> modifiedFollowing(date, calendar);
            case PRECEDING -> preceding(date, calendar);
            case MODIFIED_PRECEDING -> modifiedPreceding(date, calendar);
            case UNADJUSTED -> date;
        };
    }

    public static LocalDate addBusinessDays(LocalDate date, int businessDays, HolidayCalendar calendar) {
        if (date == null || calendar == null) {
            throw new IllegalArgumentException("Date and holiday calendar are required");
        }
        if (businessDays < 0) {
            throw new IllegalArgumentException("Settlement lag must not be negative");
        }
        LocalDate result = date;
        int remaining = businessDays;
        while (remaining > 0) {
            result = result.plusDays(1);
            if (calendar.isBusinessDay(result)) {
                remaining--;
            }
        }
        return result;
    }

    private static LocalDate modifiedFollowing(LocalDate date, HolidayCalendar calendar) {
        LocalDate following = following(date, calendar);
        return YearMonth.from(following).equals(YearMonth.from(date))
                ? following
                : preceding(date, calendar);
    }

    private static LocalDate modifiedPreceding(LocalDate date, HolidayCalendar calendar) {
        LocalDate preceding = preceding(date, calendar);
        return YearMonth.from(preceding).equals(YearMonth.from(date))
                ? preceding
                : following(date, calendar);
    }

    private static LocalDate following(LocalDate date, HolidayCalendar calendar) {
        LocalDate adjusted = date;
        while (!calendar.isBusinessDay(adjusted)) {
            adjusted = adjusted.plusDays(1);
        }
        return adjusted;
    }

    private static LocalDate preceding(LocalDate date, HolidayCalendar calendar) {
        LocalDate adjusted = date;
        while (!calendar.isBusinessDay(adjusted)) {
            adjusted = adjusted.minusDays(1);
        }
        return adjusted;
    }
}
