package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.FlightStatusResponse;
import com.makemytrip.demo.dto.StatusUpdateRequest;
import com.makemytrip.demo.dto.TrackedFlightResponse;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.FlightUpdate;
import com.makemytrip.demo.models.TrackedFlight;
import com.makemytrip.demo.repositaries.FlightInventoryRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import com.makemytrip.demo.repositaries.TrackedFlightRepositary;
import com.makemytrip.demo.services.FlightTimeline.Plan;
import com.makemytrip.demo.services.FlightTimeline.Update;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FlightStatusServices {

    private static final Logger log = LoggerFactory.getLogger(FlightStatusServices.class);
    private static final int MOST_TRACKED = 10;
    private static final List<FlightStatus> BOARD_ORDER = List.of(FlightStatus.BOARDING, FlightStatus.DELAYED,
            FlightStatus.CANCELLED, FlightStatus.DEPARTED, FlightStatus.SCHEDULED, FlightStatus.LANDED);

    // The demo flight: one real second is four minutes, so the journey takes about two minutes.
    private static final String DEMO = "DEMO";
    private static final int DEMO_SPEED = 240;
    private static final Duration DEMO_START = Duration.ofMinutes(245);
    private static final Plan DEMO_PLAN = new Plan(60, 75, "Bad weather", "B4", -10, "Strong tailwind");

    private final FlightRepositary flightRepositary;
    private final FlightSearchRepositary flightSearch;
    private final FlightInventoryRepositary flightInventory;
    private final TrackedFlightRepositary trackedFlights;

    public FlightStatusServices(
            FlightRepositary flightRepositary,
            FlightSearchRepositary flightSearch,
            FlightInventoryRepositary flightInventory,
            TrackedFlightRepositary trackedFlights
    ) {
        this.flightRepositary = flightRepositary;
        this.flightSearch = flightSearch;
        this.flightInventory = flightInventory;
        this.trackedFlights = trackedFlights;
    }

    public FlightStatusResponse status(String flightId) {
        return statusOf(findOrThrow(flightId), Instant.now());
    }

    // Flights that left in the last few hours or leave within a day. Flights with news come first, landed ones last.
    public List<FlightStatusResponse> board(String number) {
        Instant now = Instant.now();
        return flightSearch.findBetween(now.minus(Duration.ofHours(6)), now.plus(Duration.ofHours(24)), number).stream()
                .map(flight -> statusOf(flight, now))
                .sorted(Comparator.<FlightStatusResponse>comparingInt(f -> BOARD_ORDER.indexOf(f.status()))
                        .thenComparing(FlightStatusResponse::expectedDeparture)).toList();
    }

    static FlightStatusResponse statusOf(Flight flight, Instant now) {
        return toResponse(flight, FlightTimeline.updates(flight, FlightTimeline.planFor(flight), now), false);
    }

    public List<TrackedFlightResponse> tracked(String userId) {
        return tracked(userId, Instant.now());
    }

    List<TrackedFlightResponse> tracked(String userId, Instant now) {
        List<TrackedFlight> mine = trackedFlights.findByUserIdOrderByStartedAtDesc(userId);
        List<String> ids = mine.stream().map(TrackedFlight::getFlightId).filter(id -> !id.equals(DEMO)).toList();
        Map<String, Flight> flights = ids.isEmpty() ? Map.of() : flightRepositary.findAllById(ids).stream()
                .collect(Collectors.toMap(Flight::getId, Function.identity()));
        List<TrackedFlightResponse> result = new ArrayList<>();
        for (TrackedFlight tracked : mine) {
            if (tracked.getFlightId().equals(DEMO)) {
                result.add(withUnseen(tracked, demoStatus(tracked.getStartedAt(), now)));
            } else if (flights.containsKey(tracked.getFlightId())) {
                result.add(withUnseen(tracked, statusOf(flights.get(tracked.getFlightId()), now)));
            }
        }
        return result;
    }

    public TrackedFlightResponse track(String userId, String flightId) {
        Flight flight = findOrThrow(flightId);
        TrackedFlight tracked = trackedFlights.findById(id(userId, flightId)).orElse(null);
        if (tracked == null) {
            if (trackedFlights.countByUserId(userId) >= MOST_TRACKED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "You can track " + MOST_TRACKED + " flights at a time. Stop tracking one first.");
            }
            tracked = save(userId, flightId, flight.getArrivalTime().plus(Duration.ofDays(2)));
        }
        return withUnseen(tracked, statusOf(flight, Instant.now()));
    }

    // After paying, the flight is followed automatically. A problem here must never spoil the payment.
    void trackAfterPayment(String userId, String flightId) {
        try {
            track(userId, flightId);
        } catch (RuntimeException ex) {
            log.warn("Could not track flight {} after payment: {}", flightId, ex.getMessage());
        }
    }

    // Starting it again restarts the journey.
    public TrackedFlightResponse startDemo(String userId) {
        Instant now = Instant.now();
        TrackedFlight tracked = save(userId, DEMO, now.plus(Duration.ofDays(1)));
        return withUnseen(tracked, demoStatus(now, now));
    }

    public void markSeen(String userId) {
        trackedFlights.markSeen(userId, Instant.now());
    }

    public void stopTracking(String userId, String flightId) {
        trackedFlights.deleteByUserIdAndFlightId(userId, flightId);
    }

    public FlightStatusResponse addUpdate(String flightId, StatusUpdateRequest request) {
        if (request.status() == FlightStatus.DELAYED && request.delayMinutes() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Say how many minutes the flight is delayed");
        }
        boolean badNews = request.status() == FlightStatus.DELAYED || request.status() == FlightStatus.CANCELLED;
        if (badNews && request.reason() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Give travellers a reason");
        }
        Instant now = Instant.now();
        FlightUpdate update = new FlightUpdate(now, request.status(), request.delayMinutes(), request.reason());
        return flightInventory.addUpdate(flightId, update).map(flight -> statusOf(flight, now)).orElseThrow(this::notFound);
    }

    private TrackedFlight save(String userId, String flightId, Instant expiresAt) {
        Instant now = Instant.now();
        TrackedFlight tracked = new TrackedFlight();
        tracked.setId(id(userId, flightId));
        tracked.setUserId(userId);
        tracked.setFlightId(flightId);
        tracked.setStartedAt(now);
        tracked.setSeenAt(now);
        tracked.setExpiresAt(expiresAt);
        return trackedFlights.save(tracked);
    }

    private FlightStatusResponse demoStatus(Instant startedAt, Instant now) {
        Flight flight = new Flight();
        flight.setId(DEMO);
        flight.setFlightNumber("DEMO1");
        flight.setAirline("Demo flight");
        flight.setFromCode("DEL");
        flight.setFromCity("Delhi");
        flight.setToCode("GOI");
        flight.setToCity("Goa");
        flight.setDepartureTime(startedAt.plus(DEMO_START));
        flight.setArrivalTime(flight.getDepartureTime().plus(Duration.ofMinutes(155)));
        Instant fastNow = startedAt.plus(Duration.between(startedAt, now).multipliedBy(DEMO_SPEED));
        // The news is shown at the real time when it appeared, not at the time on the fast clock.
        List<Update> updates = FlightTimeline.updates(flight, DEMO_PLAN, fastNow).stream()
                .map(u -> new Update(startedAt.plus(Duration.between(startedAt, u.at()).dividedBy(DEMO_SPEED)),
                        u.status(), u.title(), u.reason(), u.departure(), u.arrival(), u.important()))
                .toList();
        return toResponse(flight, updates, true);
    }

    private static FlightStatusResponse toResponse(Flight f, List<Update> updates, boolean demo) {
        Update last = updates.isEmpty() ? null : updates.get(updates.size() - 1);
        Instant departure = last == null ? f.getDepartureTime() : last.departure();
        List<FlightStatusResponse.Update> newestFirst = new ArrayList<>();
        for (Update u : updates) {
            newestFirst.add(0, new FlightStatusResponse.Update(u.at(), u.status(), u.title(), u.reason(),
                    u.departure(), u.arrival(), u.important()));
        }
        return new FlightStatusResponse(f.getId(), f.getFlightNumber(), f.getAirline(), f.getFromCode(), f.getFromCity(),
                f.getToCode(), f.getToCity(), f.getDepartureTime(), f.getArrivalTime(), departure,
                last == null ? f.getArrivalTime() : last.arrival(),
                (int) Duration.between(f.getDepartureTime(), departure).toMinutes(),
                last == null ? f.getStatus() : last.status(), last == null ? "On schedule" : last.title(),
                last == null ? null : last.reason(), newestFirst, demo);
    }

    private TrackedFlightResponse withUnseen(TrackedFlight tracked, FlightStatusResponse status) {
        long unseen = status.updates().stream()
                .filter(u -> u.important() && u.at().isAfter(tracked.getSeenAt())).count();
        return new TrackedFlightResponse(status, unseen);
    }

    static String id(String userId, String flightId) {
        return userId + "|" + flightId;
    }

    private Flight findOrThrow(String flightId) {
        return flightRepositary.findById(flightId).orElseThrow(this::notFound);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found");
    }
}
