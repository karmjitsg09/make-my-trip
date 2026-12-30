package com.makemytrip.demo.services;

import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.FlightUpdate;
import com.makemytrip.demo.services.FlightTimeline.Plan;
import com.makemytrip.demo.services.FlightTimeline.Update;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FlightTimelineTests {

    private static final Instant DEPARTURE = Instant.parse("2027-02-10T06:00:00Z");
    private static final Instant ARRIVAL = Instant.parse("2027-02-10T08:00:00Z");
    // Delayed by 60 minutes at first, then 75. It lands 10 minutes early compared with that.
    private static final Plan LATE = new Plan(60, 75, "Bad weather", "B4", -10, "Strong tailwind");
    private static final Plan ON_TIME = new Plan(0, 0, null, "A1", 0, null);

    @Test
    void nothingIsKnownMoreThanADayBefore() {
        assertThat(FlightTimeline.updates(flight(), LATE, DEPARTURE.minus(Duration.ofHours(25)))).isEmpty();
    }

    @Test
    void anOnTimeFlightBoardsDepartsAndLands() {
        List<Update> updates = FlightTimeline.updates(flight(), ON_TIME, ARRIVAL);
        assertThat(updates).extracting(Update::status).containsExactly(FlightStatus.SCHEDULED, FlightStatus.BOARDING,
                FlightStatus.DEPARTED, FlightStatus.LANDED);
        assertThat(updates).extracting(Update::title)
                .containsExactly("On time", "Boarding at gate A1", "Departed", "Landed");
        assertThat(updates.get(1).at()).isEqualTo(DEPARTURE.minus(Duration.ofMinutes(40)));
    }

    @Test
    void aDelayHasAReasonAndNewTimes() {
        Update delayed = last(FlightTimeline.updates(flight(), LATE, DEPARTURE.minus(Duration.ofHours(4))));
        assertThat(delayed.title()).isEqualTo("Delayed by 1h");
        assertThat(delayed.reason()).isEqualTo("Bad weather");
        assertThat(delayed.departure()).isEqualTo(DEPARTURE.plus(Duration.ofMinutes(60)));
        assertThat(delayed.arrival()).isEqualTo(ARRIVAL.plus(Duration.ofMinutes(60)));
        assertThat(delayed.important()).isTrue();

        Update revised = last(FlightTimeline.updates(flight(), LATE, DEPARTURE.minus(Duration.ofMinutes(90))));
        assertThat(revised.title()).isEqualTo("Now delayed by 1h 15m");
    }

    @Test
    void theArrivalTimeCanChangeInTheAir() {
        Update flying = last(FlightTimeline.updates(flight(), LATE, ARRIVAL.plus(Duration.ofMinutes(60))));
        assertThat(flying.status()).isEqualTo(FlightStatus.DEPARTED);
        assertThat(flying.title()).isEqualTo("Arriving 10 minutes earlier than expected");
        assertThat(flying.arrival()).isEqualTo(ARRIVAL.plus(Duration.ofMinutes(65)));
        Update landed = last(FlightTimeline.updates(flight(), LATE, ARRIVAL.plus(Duration.ofMinutes(65))));
        assertThat(landed.status()).isEqualTo(FlightStatus.LANDED);
    }

    @Test
    void theSameFlightAlwaysGetsTheSamePlan() {
        assertThat(FlightTimeline.planFor(flight())).isEqualTo(FlightTimeline.planFor(flight()));
        long late = 0;
        for (int day = 0; day < 200; day++) {
            Flight flight = flight();
            flight.setDepartureTime(DEPARTURE.plus(Duration.ofDays(day)));
            late += FlightTimeline.planFor(flight).firstDelay() > 0 ? 1 : 0;
        }
        assertThat(late).isBetween(40L, 120L);
    }

    // What a person at the airline says counts more than the made-up feed.
    @Test
    void anAdminUpdateReplacesTheFeedAndTheFlightStillLands() {
        Flight flight = flight();
        Instant said = DEPARTURE.minus(Duration.ofHours(5));
        flight.setUpdates(List.of(new FlightUpdate(said, FlightStatus.DELAYED, 120, "Crew change")));
        List<Update> before = FlightTimeline.updates(flight, LATE, DEPARTURE.minus(Duration.ofMinutes(90)));
        assertThat(before).extracting(Update::title).containsExactly("On time", "Delayed by 2h");
        assertThat(last(before).reason()).isEqualTo("Crew change");
        List<Update> after = FlightTimeline.updates(flight, LATE, ARRIVAL.plus(Duration.ofHours(3)));
        assertThat(after).extracting(Update::status).containsExactly(FlightStatus.SCHEDULED, FlightStatus.DELAYED,
                FlightStatus.BOARDING, FlightStatus.DEPARTED, FlightStatus.LANDED);
        assertThat(last(after).at()).isEqualTo(ARRIVAL.plus(Duration.ofHours(2)));
    }

    @Test
    void aCancelledFlightNeverTakesOff() {
        Flight flight = flight();
        flight.setUpdates(List.of(
                new FlightUpdate(DEPARTURE.minus(Duration.ofHours(30)), FlightStatus.CANCELLED, 0, "Storm")));
        List<Update> updates = FlightTimeline.updates(flight, LATE, ARRIVAL.plus(Duration.ofDays(1)));
        assertThat(updates).extracting(Update::title).containsExactly("Cancelled");
    }

    private Update last(List<Update> updates) {
        return updates.get(updates.size() - 1);
    }

    private Flight flight() {
        Flight flight = new Flight();
        flight.setFlightNumber("NLG101");
        flight.setDepartureTime(DEPARTURE);
        flight.setArrivalTime(ARRIVAL);
        return flight;
    }
}
