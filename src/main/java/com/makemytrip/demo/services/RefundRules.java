package com.makemytrip.demo.services;

import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.RefundRule;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

// Decides how much is refunded. No database here, so every case is easy to test.
// The flight is null for hotel bookings.
final class RefundRules {

    private static final Duration FIRST_DAY = Duration.ofHours(24);
    private static final Duration EARLY_NOTICE = Duration.ofDays(3);
    private static final LocalTime CHECK_IN_TIME = LocalTime.of(14, 0);

    private RefundRules() {
    }

    static RefundRule choose(Booking booking, Flight flight, Instant now) {
        if (booking.getStatus() == BookingStatus.PENDING) {
            return RefundRule.NOT_PAID;
        }
        if (cancelledByAirline(flight)) {
            return RefundRule.FLIGHT_CANCELLED;
        }
        // Counted from when the booking was made, not from departure. Exactly 24 hours is included.
        if (!now.isAfter(booking.getCreatedAt().plus(FIRST_DAY))) {
            return RefundRule.WITHIN_24_HOURS;
        }
        return now.isAfter(tripStart(booking, flight).minus(EARLY_NOTICE)) ? RefundRule.LATE : RefundRule.EARLY;
    }

    static boolean hasStarted(Booking booking, Flight flight, Instant now) {
        if (cancelledByAirline(flight)) {
            return false;
        }
        boolean left = flight != null
                && (flight.getStatus() == FlightStatus.DEPARTED || flight.getStatus() == FlightStatus.LANDED);
        return left || !now.isBefore(tripStart(booking, flight));
    }

    static BigDecimal amount(BigDecimal paid, RefundRule rule) {
        return paid.multiply(BigDecimal.valueOf(rule.getPercent())).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    // Skips Saturdays and Sundays. Public holidays are not known here.
    static Instant addWorkingDays(Instant from, int days) {
        ZonedDateTime date = from.atZone(FlightSearchRepositary.INDIA);
        for (int added = 0; added < days; ) {
            date = date.plusDays(1);
            if (date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return date.toInstant();
    }

    private static boolean cancelledByAirline(Flight flight) {
        return flight != null && flight.getStatus() == FlightStatus.CANCELLED;
    }

    private static Instant tripStart(Booking booking, Flight flight) {
        if (booking.getType() == BookingType.HOTEL) {
            return LocalDate.parse(booking.getCheckIn()).atTime(CHECK_IN_TIME)
                    .atZone(FlightSearchRepositary.INDIA).toInstant();
        }
        // The flight's own time, in case it was delayed after booking.
        return flight != null ? flight.getDepartureTime() : booking.getDepartureTime();
    }
}
