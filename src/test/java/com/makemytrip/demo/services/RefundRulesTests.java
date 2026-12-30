package com.makemytrip.demo.services;

import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.RefundRule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RefundRulesTests {

    private static final Instant BOOKED = Instant.parse("2027-01-04T06:00:00Z");
    private static final Instant DEPARTS = BOOKED.plus(Duration.ofDays(30));
    private static final Duration DAY = Duration.ofHours(24);

    @Test
    void justBefore24HoursGivesHalf() {
        assertThat(ruleAt(BOOKED.plus(DAY).minusMillis(1))).isEqualTo(RefundRule.WITHIN_24_HOURS);
        assertThat(RefundRule.WITHIN_24_HOURS.getPercent()).isEqualTo(50);
    }

    @Test
    void exactly24HoursStillGivesHalf() {
        assertThat(ruleAt(BOOKED.plus(DAY))).isEqualTo(RefundRule.WITHIN_24_HOURS);
    }

    @Test
    void justAfter24HoursGivesAQuarter() {
        assertThat(ruleAt(BOOKED.plus(DAY).plusMillis(1))).isEqualTo(RefundRule.EARLY);
        assertThat(RefundRule.EARLY.getPercent()).isEqualTo(25);
    }

    @Test
    void exactlyThreeDaysBeforeTheTripStillGivesAQuarter() {
        assertThat(ruleAt(DEPARTS.minus(Duration.ofDays(3)))).isEqualTo(RefundRule.EARLY);
    }

    @Test
    void lessThanThreeDaysBeforeTheTripGivesNothing() {
        assertThat(ruleAt(DEPARTS.minus(Duration.ofDays(3)).plusMillis(1))).isEqualTo(RefundRule.LATE);
        assertThat(RefundRule.LATE.getPercent()).isZero();
    }

    @Test
    void the24HoursCountFromBookingEvenWhenTheTripIsTomorrow() {
        Booking booking = flightBooking();
        Flight flight = flight(FlightStatus.SCHEDULED, BOOKED.plus(Duration.ofHours(20)));
        assertThat(RefundRules.choose(booking, flight, BOOKED.plus(Duration.ofHours(10))))
                .isEqualTo(RefundRule.WITHIN_24_HOURS);
    }

    @Test
    void unpaidBookingHasNothingToRefund() {
        Booking booking = flightBooking();
        booking.setStatus(BookingStatus.PENDING);
        assertThat(RefundRules.choose(booking, flight(FlightStatus.SCHEDULED, DEPARTS), BOOKED))
                .isEqualTo(RefundRule.NOT_PAID);
    }

    @Test
    void airlineCancellingGivesEverythingBack() {
        Flight flight = flight(FlightStatus.CANCELLED, DEPARTS);
        Instant afterDeparture = DEPARTS.plusSeconds(60);
        assertThat(RefundRules.hasStarted(flightBooking(), flight, afterDeparture)).isFalse();
        assertThat(RefundRules.choose(flightBooking(), flight, afterDeparture)).isEqualTo(RefundRule.FLIGHT_CANCELLED);
        assertThat(RefundRule.FLIGHT_CANCELLED.getPercent()).isEqualTo(100);
    }

    @Test
    void flightHasStartedFromItsDepartureTime() {
        Flight flight = flight(FlightStatus.SCHEDULED, DEPARTS);
        assertThat(RefundRules.hasStarted(flightBooking(), flight, DEPARTS.minusMillis(1))).isFalse();
        assertThat(RefundRules.hasStarted(flightBooking(), flight, DEPARTS)).isTrue();
    }

    @Test
    void delayedFlightUsesItsNewDepartureTime() {
        Flight flight = flight(FlightStatus.DELAYED, DEPARTS.plus(Duration.ofHours(2)));
        assertThat(RefundRules.hasStarted(flightBooking(), flight, DEPARTS.plusSeconds(60))).isFalse();
    }

    @Test
    void flightThatLeftEarlyHasStarted() {
        Flight flight = flight(FlightStatus.DEPARTED, DEPARTS);
        assertThat(RefundRules.hasStarted(flightBooking(), flight, DEPARTS.minusSeconds(60))).isTrue();
    }

    @Test
    void hotelStayStartsAtTwoInTheAfternoonInIndia() {
        Booking booking = new Booking();
        booking.setType(BookingType.HOTEL);
        booking.setCheckIn("2027-02-10");
        Instant twoPm = Instant.parse("2027-02-10T08:30:00Z");
        assertThat(RefundRules.hasStarted(booking, null, twoPm.minusMillis(1))).isFalse();
        assertThat(RefundRules.hasStarted(booking, null, twoPm)).isTrue();
    }

    @Test
    void amountIsRoundedToPaise() {
        assertThat(RefundRules.amount(new BigDecimal("999.99"), RefundRule.WITHIN_24_HOURS))
                .isEqualTo(new BigDecimal("500.00"));
        assertThat(RefundRules.amount(new BigDecimal("999.99"), RefundRule.FLIGHT_CANCELLED))
                .isEqualTo(new BigDecimal("999.99"));
        assertThat(RefundRules.amount(new BigDecimal("999.99"), RefundRule.LATE))
                .isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void workingDaysSkipSaturdayAndSunday() {
        // Friday 8 January 2027 plus 7 working days is Tuesday 19 January.
        assertThat(RefundRules.addWorkingDays(Instant.parse("2027-01-08T06:00:00Z"), 7))
                .isEqualTo(Instant.parse("2027-01-19T06:00:00Z"));
    }

    private RefundRule ruleAt(Instant now) {
        return RefundRules.choose(flightBooking(), flight(FlightStatus.SCHEDULED, DEPARTS), now);
    }

    private Booking flightBooking() {
        Booking booking = new Booking();
        booking.setType(BookingType.FLIGHT);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setCreatedAt(BOOKED);
        booking.setDepartureTime(DEPARTS);
        return booking;
    }

    private Flight flight(FlightStatus status, Instant departure) {
        Flight flight = new Flight();
        flight.setStatus(status);
        flight.setDepartureTime(departure);
        return flight;
    }
}
