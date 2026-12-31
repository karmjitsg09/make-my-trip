package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.CabinOffer;
import com.makemytrip.demo.dto.FlightResponse;
import com.makemytrip.demo.dto.HotelResponse;
import com.makemytrip.demo.dto.SavedItemResponse;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.SavedItem;
import com.makemytrip.demo.repositaries.SavedItemRepositary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// The user's saved list. It shows if a price went up or down since the heart was pressed.
@Service
public class SavedServices {

    private static final int MOST_ITEMS = 30;

    private final SavedItemRepositary savedItems;
    private final FlightServices flightServices;
    private final HotelServices hotelServices;

    public SavedServices(SavedItemRepositary savedItems, FlightServices flightServices, HotelServices hotelServices) {
        this.savedItems = savedItems;
        this.flightServices = flightServices;
        this.hotelServices = hotelServices;
    }

    public List<SavedItemResponse> mine(String userId) {
        Instant now = Instant.now();
        List<SavedItem> items = savedItems.findByUserIdOrderBySavedAtDesc(userId).stream()
                .filter(item -> item.getExpiresAt() == null || item.getExpiresAt().isAfter(now)).toList();
        Map<String, FlightResponse> flights = flightServices.allOpen(ids(items, BookingType.FLIGHT)).stream()
                .collect(Collectors.toMap(FlightResponse::id, Function.identity()));
        Map<String, HotelResponse> hotels = hotelServices.allOpen(ids(items, BookingType.HOTEL)).stream()
                .collect(Collectors.toMap(HotelResponse::id, Function.identity()));
        return items.stream().map(item -> item.getType() == BookingType.FLIGHT
                ? withFlight(item, flights.get(item.getTargetId()))
                : withHotel(item, hotels.get(item.getTargetId()))).toList();
    }

    public void save(String userId, BookingType type, String targetId) {
        String id = id(userId, type, targetId);
        // Pressing the heart again keeps the first price, so a price drop stays visible.
        if (savedItems.existsById(id)) {
            return;
        }
        SavedItem item = type == BookingType.FLIGHT ? forFlight(targetId) : forHotel(targetId);
        if (savedItems.countByUserId(userId) >= MOST_ITEMS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You can save " + MOST_ITEMS + " places. Remove one first.");
        }
        item.setId(id);
        item.setUserId(userId);
        item.setType(type);
        item.setTargetId(targetId);
        item.setSavedAt(Instant.now());
        savedItems.save(item);
    }

    public void remove(String userId, BookingType type, String targetId) {
        savedItems.deleteById(id(userId, type, targetId));
    }

    private SavedItem forFlight(String id) {
        FlightResponse flight = flightServices.getPublic(id);
        if (!flight.departureTime().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This flight has already left");
        }
        SavedItem item = new SavedItem();
        item.setTitle(flight.flightNumber() + ", " + flight.fromCode() + " to " + flight.toCode());
        item.setCity(flight.toCity());
        item.setPrice(flight.basePrice());
        item.setExpiresAt(flight.departureTime());
        return item;
    }

    private SavedItem forHotel(String id) {
        HotelResponse hotel = hotelServices.getPublic(id);
        SavedItem item = new SavedItem();
        item.setTitle(hotel.name());
        item.setCity(hotel.city());
        item.setPrice(hotel.lowestPrice());
        return item;
    }

    private SavedItemResponse withHotel(SavedItem item, HotelResponse hotel) {
        String image = hotel == null || hotel.images().isEmpty() ? null : hotel.images().get(0);
        return SavedItemResponse.from(item, image, null, hotel == null ? null : hotel.lowestPrice());
    }

    private SavedItemResponse withFlight(SavedItem item, FlightResponse flight) {
        CabinOffer cheapest = flight == null || flight.liveStatus() == FlightStatus.CANCELLED ? null
                : flight.cabins().stream().filter(cabin -> cabin.availableSeats() > 0)
                .min(Comparator.comparing(CabinOffer::price)).orElse(null);
        return cheapest == null ? SavedItemResponse.from(item, null, null, null)
                : SavedItemResponse.from(item, null, cheapest.type(), cheapest.price());
    }

    private List<String> ids(List<SavedItem> items, BookingType type) {
        return items.stream().filter(item -> item.getType() == type).map(SavedItem::getTargetId).toList();
    }

    private String id(String userId, BookingType type, String targetId) {
        return userId + "|" + type + "|" + targetId;
    }
}
