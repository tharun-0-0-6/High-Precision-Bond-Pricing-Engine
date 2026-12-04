package com.bondiq.calculation.schedule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record HolidayCalendar(Set<LocalDate> holidays, Set<DayOfWeek> weekendDays) {

    public HolidayCalendar {
        if (holidays == null || weekendDays == null) {
            throw new IllegalArgumentException("Holiday dates and weekend days must be non-null");
        }
        for (LocalDate holiday : holidays) {
            if (holiday == null) {
                throw new IllegalArgumentException("Holiday dates must not contain null");
            }
        }
        for (DayOfWeek weekendDay : weekendDays) {
            if (weekendDay == null) {
                throw new IllegalArgumentException("Weekend days must not contain null");
            }
        }
        if (weekendDays.size() == DayOfWeek.values().length) {
            throw new IllegalArgumentException("A holiday calendar must contain at least one business weekday");
        }
        holidays = Set.copyOf(holidays);
        weekendDays = Set.copyOf(weekendDays);
    }

    public static HolidayCalendar weekendsOnly() {
        return new HolidayCalendar(Set.of(), Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
    }

    public static HolidayCalendar of(List<LocalDate> holidays) {
        if (holidays == null) {
            throw new IllegalArgumentException("Holiday dates must be non-null");
        }
        for (LocalDate holiday : holidays) {
            if (holiday == null) {
                throw new IllegalArgumentException("Holiday dates must not contain null");
            }
        }
        return new HolidayCalendar(Set.copyOf(holidays), Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
    }

    public boolean isBusinessDay(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Date must not be null");
        }
        return !weekendDays.contains(date.getDayOfWeek()) && !holidays.contains(date);
    }
}
