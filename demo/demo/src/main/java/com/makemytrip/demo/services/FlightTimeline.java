package com.makemytrip.demo.services;

import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.FlightUpdate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Our mock airline feed. It works out from the clock what has happened to a flight so far, so nothing has
// to be saved and every visitor sees the same news. The same flight always gets the same plan.
final class FlightTimeline {

    record Update(Instant at, FlightStatus status, String title, String reason,
                  Instant departure, Instant arrival, boolean important) {
    }

    // The delay in minutes, first and after the change. arrivalShift is how much the time in the air changes.
    record Plan(int firstDelay, int delay, String reason, String gate, int arrivalShift, String shiftReason) {
    }

    private static final int[] DELAYS = {0, 0, 0, 0, 0, 0, 45, 60, 90, 120};
    private static final List<String> REASONS = List.of("Bad weather", "The aircraft arrived late",
            "Air traffic control limits", "A technical check", "Fog at the airport");

    private FlightTimeline() {
    }

    static Plan planFor(Flight flight) {
        int seed = Math.floorMod((flight.getFlightNumber() + flight.getDepartureTime()).hashCode(), 1_000_000);
        int first = DELAYS[seed % DELAYS.length];
        int delay = first == 0 ? 0 : first + (seed / 10 % 2 == 0 ? 15 : -15);
        int shift = new int[]{-10, 0, 10}[seed / 100 % 3];
        String gate = "ABC".charAt(seed / 7 % 3) + String.valueOf(1 + seed / 11 % 20);
        return new Plan(first, delay, first == 0 ? null : REASONS.get(seed / 13 % REASONS.size()), gate, shift,
                shift < 0 ? "Strong tailwind" : shift > 0 ? "Waiting to land" : null);
    }

    // Everything that has happened until now, oldest first
    static List<Update> updates(Flight flight, Plan plan, Instant now) {
        List<FlightUpdate> byAdmin = flight.getUpdates();
        List<Update> result = new ArrayList<>();
        if (byAdmin.isEmpty()) {
            result.addAll(beforeBoarding(flight, plan));
            result.addAll(journey(flight, plan.delay(), plan));
        } else {
            // An admin knows better than the feed. After that, the flight still boards, departs and lands.
            Instant firstWord = byAdmin.get(0).getAt();
            beforeBoarding(flight, plan).stream().filter(u -> u.at().isBefore(firstWord)).forEach(result::add);
            byAdmin.forEach(u -> result.add(fromAdmin(flight, u)));
            FlightUpdate last = byAdmin.get(byAdmin.size() - 1);
            if (last.getStatus() != FlightStatus.CANCELLED) {
                Plan calm = new Plan(0, last.getDelayMinutes(), null, plan.gate(), 0, null);
                journey(flight, last.getDelayMinutes(), calm).stream()
                        .filter(u -> u.at().isAfter(last.getAt()) && u.status().compareTo(last.getStatus()) > 0)
                        .forEach(result::add);
            }
        }
        return result.stream().filter(u -> !u.at().isAfter(now)).toList();
    }

    static String lengthOf(int minutes) {
        int hours = minutes / 60;
        int rest = minutes % 60;
        return hours == 0 ? rest + "m" : rest == 0 ? hours + "h" : hours + "h " + rest + "m";
    }

    private static List<Update> beforeBoarding(Flight flight, Plan plan) {
        Instant departure = flight.getDepartureTime();
        List<Update> updates = new ArrayList<>();
        updates.add(update(flight, departure.minus(Duration.ofHours(24)), FlightStatus.SCHEDULED, "On time", null, 0, 0, false));
        if (plan.firstDelay() > 0) {
            updates.add(update(flight, departure.minus(Duration.ofHours(4)), FlightStatus.DELAYED,
                    "Delayed by " + lengthOf(plan.firstDelay()), plan.reason(), plan.firstDelay(), 0, true));
            updates.add(update(flight, departure.minus(Duration.ofMinutes(90)), FlightStatus.DELAYED,
                    "Now delayed by " + lengthOf(plan.delay()), plan.reason(), plan.delay(), 0, true));
        }
        return updates;
    }

    private static List<Update> journey(Flight flight, int delay, Plan plan) {
        Instant departure = flight.getDepartureTime().plus(Duration.ofMinutes(delay));
        Instant arrival = flight.getArrivalTime().plus(Duration.ofMinutes(delay + plan.arrivalShift()));
        List<Update> updates = new ArrayList<>();
        updates.add(update(flight, departure.minus(Duration.ofMinutes(40)), FlightStatus.BOARDING,
                "Boarding at gate " + plan.gate(), plan.reason(), delay, 0, true));
        updates.add(update(flight, departure, FlightStatus.DEPARTED, "Departed", null, delay, 0, true));
        if (plan.arrivalShift() != 0) {
            Duration half = Duration.between(flight.getDepartureTime(), flight.getArrivalTime()).dividedBy(2);
            updates.add(update(flight, departure.plus(half), FlightStatus.DEPARTED,
                    "Arriving " + Math.abs(plan.arrivalShift()) + " minutes "
                            + (plan.arrivalShift() < 0 ? "earlier" : "later") + " than expected",
                    plan.shiftReason(), delay, plan.arrivalShift(), true));
        }
        updates.add(update(flight, arrival, FlightStatus.LANDED, "Landed", null, delay, plan.arrivalShift(), true));
        return updates;
    }

    private static Update fromAdmin(Flight flight, FlightUpdate u) {
        String title = switch (u.getStatus()) {
            case SCHEDULED -> "On time";
            case DELAYED -> u.getDelayMinutes() == 0 ? "Delayed" : "Delayed by " + lengthOf(u.getDelayMinutes());
            case BOARDING -> "Boarding";
            case DEPARTED -> "Departed";
            case LANDED -> "Landed";
            case CANCELLED -> "Cancelled";
        };
        return update(flight, u.getAt(), u.getStatus(), title, u.getReason(), u.getDelayMinutes(), 0, true);
    }

    private static Update update(Flight flight, Instant at, FlightStatus status, String title, String reason,
                                 int delay, int arrivalShift, boolean important) {
        return new Update(at, status, title, reason, flight.getDepartureTime().plus(Duration.ofMinutes(delay)),
                flight.getArrivalTime().plus(Duration.ofMinutes(delay + arrivalShift)), important);
    }
}
