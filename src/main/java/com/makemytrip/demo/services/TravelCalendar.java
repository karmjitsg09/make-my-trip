package com.makemytrip.demo.services;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Set;

// The days when more people travel in India.
final class TravelCalendar {

    private static final Set<MonthDay> FIXED_HOLIDAYS = Set.of(
            MonthDay.of(1, 26),  // Republic Day
            MonthDay.of(8, 15),  // Independence Day
            MonthDay.of(10, 2)   // Gandhi Jayanti
    );

    // These move every year, so add the new dates once a year.
    private static final Set<LocalDate> MOVING_HOLIDAYS = Set.of(
            LocalDate.of(2027, 3, 22),  // Holi
            LocalDate.of(2027, 10, 9),  // Dussehra
            LocalDate.of(2027, 10, 29)  // Diwali
    );

    private TravelCalendar() {
    }

    static boolean isPeak(LocalDate date) {
        MonthDay day = MonthDay.from(date);
        boolean yearEnd = !day.isBefore(MonthDay.of(12, 20)) || !day.isAfter(MonthDay.of(1, 5));
        return yearEnd || FIXED_HOLIDAYS.contains(day) || MOVING_HOLIDAYS.contains(date);
    }

    // School holidays
    static boolean isSummer(LocalDate date) {
        MonthDay day = MonthDay.from(date);
        return !day.isBefore(MonthDay.of(5, 1)) && !day.isAfter(MonthDay.of(6, 15));
    }
}
