package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.CabinOffer;
import com.makemytrip.demo.dto.FareDay;
import com.makemytrip.demo.dto.FlightRequest;
import com.makemytrip.demo.dto.FlightResponse;
import com.makemytrip.demo.dto.FlightSearchRequest;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.PriceHistoryResponse;
import com.makemytrip.demo.dto.SeatMapResponse;
import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.FlightUpdate;
import com.makemytrip.demo.models.PriceQuote;
import com.makemytrip.demo.repositaries.FlightInventoryRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class FlightServices {

    private static final int CALENDAR_DAYS = 7;

    private final FlightRepositary flightRepositary;
    private final FlightSearchRepositary flightSearch;
    private final FlightInventoryRepositary flightInventory;
    private final PriceEngine priceEngine;
    private final PriceHistoryServices priceHistory;

    public FlightServices(
            FlightRepositary flightRepositary,
            FlightSearchRepositary flightSearch,
            FlightInventoryRepositary flightInventory,
            PriceEngine priceEngine,
            PriceHistoryServices priceHistory
    ) {
        this.flightRepositary = flightRepositary;
        this.flightSearch = flightSearch;
        this.flightInventory = flightInventory;
        this.priceEngine = priceEngine;
        this.priceHistory = priceHistory;
    }

    public PageResponse<FlightResponse> search(FlightSearchRequest request) {
        checkDateAndRoute(request);
        if (request.minPrice() != null && request.maxPrice() != null
                && request.minPrice().compareTo(request.maxPrice()) > 0) {
            throw badRequest("Minimum price cannot be more than maximum price");
        }
        if (request.minPrice() != null || request.maxPrice() != null || request.sort().startsWith("price")) {
            return searchByLivePrice(request);
        }
        List<FlightResponse> items = flightSearch.find(request).stream().map(this::toResponse).toList();
        return PageResponse.of(items, request.page(), request.size(), flightSearch.count(request));
    }

    private void checkDateAndRoute(FlightSearchRequest request) {
        if (request.date() != null && request.date().isBefore(LocalDate.now(FlightSearchRepositary.INDIA))) {
            throw badRequest("Travel date cannot be in the past");
        }
        if (request.from() != null && request.from().equalsIgnoreCase(request.to())) {
            throw badRequest("From and to airports must be different");
        }
    }

    // The cheapest price of each day around the chosen date, so people can see which day saves money.
    public List<FareDay> fareCalendar(FlightSearchRequest request) {
        if (request.from() == null || request.to() == null || request.date() == null) {
            throw badRequest("Choose both cities and a date");
        }
        checkDateAndRoute(request);
        LocalDate today = LocalDate.now(FlightSearchRepositary.INDIA);
        LocalDate threeBefore = request.date().minusDays(CALENDAR_DAYS / 2);
        LocalDate firstDay = threeBefore.isBefore(today) ? today : threeBefore;

        Map<LocalDate, BigDecimal> cheapest = new HashMap<>();
        for (Flight flight : flightSearch.findFromDay(request, firstDay, CALENDAR_DAYS)) {
            LocalDate day = flight.getDepartureTime().atZone(FlightSearchRepositary.INDIA).toLocalDate();
            cheapestMatch(flight, request).ifPresent(price -> cheapest.merge(day, price, BigDecimal::min));
        }
        return firstDay.datesUntil(firstDay.plusDays(CALENDAR_DAYS))
                .map(day -> new FareDay(day, cheapest.get(day), priceEngine.calendarNote(day))).toList();
    }

    public FlightResponse getPublic(String id) {
        return toResponse(findOpen(id));
    }

    // Hidden and deleted flights are left out.
    List<FlightResponse> allOpen(List<String> ids) {
        return ids.isEmpty() ? List.of() : flightRepositary.findAllById(ids).stream()
                .filter(Flight::isActive).map(this::toResponse).toList();
    }

    // The database knows only the standard price, so the live prices are compared here.
    // The live price is never below the standard one, so the database can still use the maximum price.
    private PageResponse<FlightResponse> searchByLivePrice(FlightSearchRequest r) {
        FlightSearchRequest withoutMinimum = new FlightSearchRequest(r.from(), r.to(), r.date(), r.passengers(),
                r.cabin(), null, r.maxPrice(), r.sort(), r.page(), r.size());
        record Match(Flight flight, BigDecimal price) {
        }
        List<Match> matches = new ArrayList<>();
        for (Flight flight : flightSearch.findAllMatching(withoutMinimum)) {
            cheapestMatch(flight, r).ifPresent(price -> matches.add(new Match(flight, price)));
        }
        if (r.sort().equals("price_asc")) {
            matches.sort(Comparator.comparing(Match::price));
        } else if (r.sort().equals("price_desc")) {
            matches.sort(Comparator.comparing(Match::price).reversed());
        }
        List<FlightResponse> items = matches.stream().skip((long) r.page() * r.size()).limit(r.size())
                .map(match -> toResponse(match.flight())).toList();
        return PageResponse.of(items, r.page(), r.size(), matches.size());
    }

    private Optional<BigDecimal> cheapestMatch(Flight flight, FlightSearchRequest r) {
        return flight.getCabins().stream()
                .filter(c -> c.getAvailableSeats() >= r.passengers())
                .filter(c -> r.cabin() == null || c.getType() == r.cabin())
                .map(c -> quote(flight, c).price())
                .filter(price -> r.minPrice() == null || price.compareTo(r.minPrice()) >= 0)
                .filter(price -> r.maxPrice() == null || price.compareTo(r.maxPrice()) <= 0)
                .min(BigDecimal::compareTo);
    }

    PriceQuote quote(Flight flight, Cabin cabin) {
        return priceEngine.flight(flight, cabin);
    }

    private FlightResponse toResponse(Flight flight) {
        return FlightResponse.from(flight, flight.getCabins().stream()
                .map(cabin -> CabinOffer.from(cabin, quote(flight, cabin))).toList(),
                FlightStatusServices.statusOf(flight, Instant.now()));
    }

    public PriceHistoryResponse priceHistory(String id, CabinType type) {
        Flight flight = findOpen(id);
        Cabin cabin = flight.getCabins().stream().filter(c -> c.getType() == type).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This flight does not have that cabin"));
        return priceHistory.history(PriceHistoryServices.flightItem(id, type), cabin.getPrice(), quote(flight, cabin).price());
    }

    // Remembers the new price if these sold seats changed it.
    void recordSoldSeats(Flight before, CabinType type, int seats) {
        record(before, type, 0, -seats, "Seats were booked");
    }

    void recordFreedSeats(Flight after, CabinType type, int seats) {
        record(after, type, -seats, 0, "Seats became free");
    }

    // The two numbers are added to the seats that are left now, to get the old and the new situation.
    private void record(Flight flight, CabinType type, int oldChange, int newChange, String reason) {
        flight.getCabins().stream().filter(c -> c.getType() == type).findFirst().ifPresent(cabin ->
                priceHistory.record(PriceHistoryServices.flightItem(flight.getId(), type),
                        quote(flight, withSeats(cabin, oldChange)).price(),
                        quote(flight, withSeats(cabin, newChange)).price(), reason));
    }

    private Cabin withSeats(Cabin cabin, int change) {
        return new Cabin(cabin.getType(), cabin.getPrice(), cabin.getTotalSeats(), cabin.getAvailableSeats() + change);
    }

    private void recordEdit(Flight before, List<Cabin> oldCabins, Flight after) {
        for (Cabin cabin : after.getCabins()) {
            oldCabins.stream().filter(old -> old.getType() == cabin.getType()).findFirst().ifPresent(old ->
                    priceHistory.record(PriceHistoryServices.flightItem(after.getId(), cabin.getType()),
                            quote(before, old).price(), quote(after, cabin).price(), "The airline changed the price"));
        }
    }

    public SeatMapResponse seatMap(String id) {
        Flight flight = findOpen(id);
        Set<String> taken = new HashSet<>(flight.getTakenSeats());
        List<SeatMapResponse.CabinSeats> cabins = flight.getCabins().stream()
                .sorted(Comparator.comparing(Cabin::getType).reversed()) // Business is at the front
                .map(cabin -> new SeatMapResponse.CabinSeats(cabin.getType(), SeatPlan.letters(cabin.getType()),
                        cabin.getAvailableSeats(),
                        SeatPlan.seats(cabin.getType(), cabin.getTotalSeats()).stream()
                                .map(s -> new SeatMapResponse.SeatView(s.number(), s.row(), s.letter(), s.position(),
                                        s.kind(), s.fee(), taken.contains(SeatPlan.key(cabin.getType(), s.number()))))
                                .toList()))
                .toList();
        return new SeatMapResponse(id, cabins);
    }

    public FlightResponse create(FlightRequest request) {
        if (!request.departureTime().isAfter(Instant.now())) {
            throw badRequest("Departure time must be in the future");
        }
        return save(copy(request, new Flight()));
    }

    public FlightResponse update(String id, FlightRequest request) {
        Flight existing = findOrThrow(id);
        List<Cabin> expectedCabins = existing.getCabins().stream()
                .map(c -> new Cabin(c.getType(), c.getPrice(), c.getTotalSeats(), c.getAvailableSeats()))
                .toList();
        // Copy into a new object so the loaded flight is not mutated before the atomic update runs.
        Flight draft = new Flight();
        draft.setId(existing.getId());
        draft.setActive(existing.isActive());
        draft.setStatus(existing.getStatus());
        draft.setCabins(expectedCabins);
        Flight edited = copy(request, draft);
        try {
            Flight updated = flightInventory.updateFlightIfSeatsUnchanged(id, edited, expectedCabins)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "Seats changed while you were editing this flight. Please reload and try again."));
            recordEdit(existing, expectedCabins, updated);
            // Also tell the people who track this flight.
            if (updated.getStatus() != existing.getStatus()) {
                updated = flightInventory.addUpdate(id, new FlightUpdate(Instant.now(), updated.getStatus(), 0, null))
                        .orElse(updated);
            }
            return toResponse(updated);
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This flight number already has a flight at that time");
        }
    }

    public FlightResponse setActive(String id, boolean active) {
        Flight updated = flightInventory.setActive(id, active).orElseThrow(this::notFound);
        return toResponse(updated);
    }

    private Flight copy(FlightRequest request, Flight flight) {
        if (request.fromCode().equalsIgnoreCase(request.toCode())) {
            throw badRequest("From and to airports must be different");
        }
        if (!request.arrivalTime().isAfter(request.departureTime())) {
            throw badRequest("Arrival time must be after departure time");
        }
        flight.setFlightNumber(request.flightNumber().trim().toUpperCase(Locale.ROOT));
        flight.setAirline(request.airline().trim());
        flight.setFromCode(request.fromCode().toUpperCase(Locale.ROOT));
        flight.setFromCity(request.fromCity().trim());
        flight.setToCode(request.toCode().toUpperCase(Locale.ROOT));
        flight.setToCity(request.toCity().trim());
        flight.setDepartureTime(request.departureTime());
        flight.setArrivalTime(request.arrivalTime());
        if (request.status() != null) {
            flight.setStatus(request.status());
        } else if (flight.getStatus() == null) {
            flight.setStatus(FlightStatus.SCHEDULED);
        }

        List<Cabin> cabins = buildCabins(request.cabins(), flight.getCabins());
        flight.setCabins(cabins);
        flight.setBasePrice(cabins.stream().map(Cabin::getPrice).min(BigDecimal::compareTo).orElseThrow());
        return flight;
    }

    // Seats already sold stay sold: changing the total never gives them back.
    private List<Cabin> buildCabins(List<FlightRequest.CabinRequest> requested, List<Cabin> current) {
        Set<CabinType> used = EnumSet.noneOf(CabinType.class);
        List<Cabin> result = new ArrayList<>();
        for (FlightRequest.CabinRequest cabin : requested) {
            if (!used.add(cabin.type())) {
                throw badRequest("Each cabin type can be added only once");
            }
            int sold = soldSeats(current, cabin.type());
            if (cabin.totalSeats() < sold) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        sold + " seats are already sold in " + cabin.type());
            }
            result.add(new Cabin(cabin.type(), cabin.price(), cabin.totalSeats(), cabin.totalSeats() - sold));
        }
        for (Cabin old : current) {
            if (!used.contains(old.getType()) && soldSeats(current, old.getType()) > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot remove " + old.getType() + " because seats are already sold");
            }
        }
        return result;
    }

    private int soldSeats(List<Cabin> cabins, CabinType type) {
        return cabins.stream().filter(c -> c.getType() == type)
                .mapToInt(c -> c.getTotalSeats() - c.getAvailableSeats()).sum();
    }

    private FlightResponse save(Flight flight) {
        try {
            return toResponse(flightRepositary.save(flight));
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This flight number already has a flight at that time");
        }
    }

    // Hidden flights look the same as missing ones.
    Flight findOpen(String id) {
        Flight flight = findOrThrow(id);
        if (!flight.isActive()) {
            throw notFound();
        }
        return flight;
    }

    private Flight findOrThrow(String id) {
        return flightRepositary.findById(id).orElseThrow(this::notFound);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found");
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
