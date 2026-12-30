package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.PriceFreezeRequest;
import com.makemytrip.demo.dto.PriceFreezeResponse;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.PriceFreeze;
import com.makemytrip.demo.models.PriceQuote;
import com.makemytrip.demo.repositaries.PriceFreezeRepositary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PriceFreezeServices {

    private static final int MOST_FREEZES = 3;

    private final PriceFreezeRepositary priceFreezes;
    private final FlightServices flightServices;
    private final HotelServices hotelServices;
    private final Duration length;

    public PriceFreezeServices(
            PriceFreezeRepositary priceFreezes,
            FlightServices flightServices,
            HotelServices hotelServices,
            @Value("${app.pricing.freeze-hours:24}") long freezeHours
    ) {
        this.priceFreezes = priceFreezes;
        this.flightServices = flightServices;
        this.hotelServices = hotelServices;
        this.length = Duration.ofHours(freezeHours);
    }

    public PriceFreezeResponse freeze(String userId, PriceFreezeRequest request) {
        Instant now = Instant.now();
        PriceFreeze freeze = request.type() == BookingType.FLIGHT ? forFlight(request) : forStay(request);
        String id = id(userId, freeze.getType(), freeze.getTargetId(), freeze.getOption(),
                freeze.getCheckIn(), freeze.getCheckOut());
        PriceFreeze existing = priceFreezes.findById(id).orElse(null);
        // Pressing the button again never gives more time.
        if (existing != null && existing.getExpiresAt().isAfter(now)) {
            return PriceFreezeResponse.from(existing);
        }
        if (priceFreezes.countByUserIdAndExpiresAtAfter(userId, now) >= MOST_FREEZES) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You can freeze " + MOST_FREEZES + " prices at a time. Remove one first.");
        }
        freeze.setId(id);
        freeze.setUserId(userId);
        freeze.setExpiresAt(now.plus(length));
        return PriceFreezeResponse.from(priceFreezes.save(freeze));
    }

    public List<PriceFreezeResponse> mine(String userId) {
        return priceFreezes.findByUserIdAndExpiresAtAfterOrderByExpiresAt(userId, Instant.now()).stream()
                .map(PriceFreezeResponse::from).toList();
    }

    public void remove(String userId, String id) {
        priceFreezes.deleteByIdAndUserId(id, userId);
    }

    // Gives back the frozen price, but only while it is active and lower than today's price.
    PriceQuote cheapest(String userId, BookingType type, String targetId, String option,
                        String checkIn, String checkOut, PriceQuote today) {
        return priceFreezes.findById(id(userId, type, targetId, option, checkIn, checkOut))
                .filter(freeze -> freeze.getExpiresAt().isAfter(Instant.now()))
                .map(PriceFreeze::getQuote)
                .filter(frozen -> frozen.price().compareTo(today.price()) < 0)
                .orElse(today);
    }

    private PriceFreeze forFlight(PriceFreezeRequest request) {
        Flight flight = flightServices.findOpen(request.targetId());
        Cabin cabin = flight.getCabins().stream().filter(c -> c.getType().name().equals(request.option())).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "This flight does not have that cabin"));
        PriceFreeze freeze = new PriceFreeze();
        freeze.setType(BookingType.FLIGHT);
        freeze.setTargetId(flight.getId());
        freeze.setOption(cabin.getType().name());
        freeze.setTitle(flight.getFlightNumber() + ", " + flight.getFromCode() + " to " + flight.getToCode());
        freeze.setQuote(flightServices.quote(flight, cabin));
        return freeze;
    }

    private PriceFreeze forStay(PriceFreezeRequest request) {
        if (request.checkIn() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose both check-in and check-out dates");
        }
        HotelServices.Stay stay = hotelServices.stay(
                request.targetId(), request.option(), request.checkIn(), request.checkOut());
        PriceFreeze freeze = new PriceFreeze();
        freeze.setType(BookingType.HOTEL);
        freeze.setTargetId(stay.hotel().getId());
        freeze.setOption(stay.room().getName());
        freeze.setCheckIn(request.checkIn().toString());
        freeze.setCheckOut(request.checkOut().toString());
        freeze.setTitle(stay.hotel().getName() + ", " + stay.room().getName());
        freeze.setQuote(stay.quote());
        return freeze;
    }

    private String id(String userId, BookingType type, String targetId, String option, String checkIn, String checkOut) {
        String text = String.join("|", userId, type.name(), targetId, option,
                String.valueOf(checkIn), String.valueOf(checkOut));
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
