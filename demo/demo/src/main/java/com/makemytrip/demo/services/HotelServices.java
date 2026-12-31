package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.HotelRequest;
import com.makemytrip.demo.dto.HotelResponse;
import com.makemytrip.demo.dto.HotelSearchRequest;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.PriceHistoryResponse;
import com.makemytrip.demo.dto.RoomOfferResponse;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.PriceQuote;
import com.makemytrip.demo.models.RoomType;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import com.makemytrip.demo.repositaries.HotelRepositary;
import com.makemytrip.demo.repositaries.HotelSearchRepositary;
import com.makemytrip.demo.repositaries.RoomInventoryRepositary;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class HotelServices {

    static final int MAX_NIGHTS = 30;

    private final HotelRepositary hotelRepositary;
    private final HotelSearchRepositary hotelSearch;
    private final RoomInventoryRepositary roomInventory;
    private final PriceEngine priceEngine;
    private final PriceHistoryServices priceHistory;

    // One room type on certain dates, with what it costs now
    record Stay(Hotel hotel, RoomType room, List<String> nights, Map<String, Integer> bookedRooms, PriceQuote quote) {
        int freeRooms() {
            // The rooms free for the whole stay depend on its busiest night.
            int mostBooked = nights.stream().mapToInt(night -> bookedRooms.getOrDefault(night, 0)).max().orElse(0);
            return Math.max(0, room.getTotalRooms() - mostBooked);
        }

        BigDecimal averageNight() {
            return quote.price().divide(BigDecimal.valueOf(nights.size()), 2, RoundingMode.HALF_UP);
        }
    }

    public HotelServices(
            HotelRepositary hotelRepositary,
            HotelSearchRepositary hotelSearch,
            RoomInventoryRepositary roomInventory,
            PriceEngine priceEngine,
            PriceHistoryServices priceHistory
    ) {
        this.hotelRepositary = hotelRepositary;
        this.hotelSearch = hotelSearch;
        this.roomInventory = roomInventory;
        this.priceEngine = priceEngine;
        this.priceHistory = priceHistory;
    }

    public PageResponse<HotelResponse> search(HotelSearchRequest request) {
        checkDates(request.checkIn(), request.checkOut());
        if (request.minPrice() != null && request.maxPrice() != null
                && request.minPrice().compareTo(request.maxPrice()) > 0) {
            throw badRequest("Minimum price cannot be more than maximum price");
        }
        if (request.checkIn() == null) {
            List<HotelResponse> items = hotelSearch.find(request).stream().map(HotelResponse::from).toList();
            return PageResponse.of(items, request.page(), request.size(), hotelSearch.count(request));
        }

        List<Hotel> matching = hotelSearch.findAllMatching(withoutMinimum(request));
        List<String> nights = stayNights(request.checkIn(), request.checkOut());
        List<String> hotelIds = matching.stream().map(Hotel::getId).toList();
        Map<String, Integer> booked = roomInventory.findBookedRooms(hotelIds, nights);

        List<HotelResponse> availableHotels = new ArrayList<>();
        for (Hotel hotel : matching) {
            // The same rooms, but with their live price for these nights
            List<RoomType> openRooms = hotel.getRoomTypes().stream()
                    .map(room -> stay(hotel, room, nights, booked))
                    .filter(stay -> stay.freeRooms() > 0)
                    .map(stay -> new RoomType(stay.room().getName(), stay.averageNight(), stay.room().getCapacity(),
                            stay.room().getTotalRooms(), stay.room().getImages()))
                    .toList();
            boolean hasMatchingRoom = openRooms.stream().anyMatch(room -> roomMatches(room, request));
            if (hasMatchingRoom) {
                // Show the cheapest room that is really free, not one that is sold out.
                BigDecimal lowestOpenPrice = openRooms.stream().map(RoomType::getPricePerNight)
                        .min(BigDecimal::compareTo).orElseThrow();
                availableHotels.add(new HotelResponse(
                        hotel.getId(), hotel.getName(), hotel.getCity(), hotel.getAddress(),
                        hotel.getDescription(), hotel.getStarRating(), hotel.getAmenities(),
                        hotel.getImages(), lowestOpenPrice, openRooms, hotel.isActive()
                ));
            }
        }

        if (request.sort().equals("price_asc")) {
            availableHotels.sort(Comparator.comparing(HotelResponse::lowestPrice));
        } else if (request.sort().equals("price_desc")) {
            availableHotels.sort(Comparator.comparing(HotelResponse::lowestPrice).reversed());
        }

        int from = Math.min(request.page() * request.size(), availableHotels.size());
        int to = Math.min(from + request.size(), availableHotels.size());
        return PageResponse.of(availableHotels.subList(from, to), request.page(), request.size(), availableHotels.size());
    }

    // The database knows only the standard price. The live price is never below it, so only the
    // maximum price can be checked there. roomMatches checks both with the live price.
    private HotelSearchRequest withoutMinimum(HotelSearchRequest r) {
        return new HotelSearchRequest(r.city(), r.checkIn(), r.checkOut(), r.guests(), null, r.maxPrice(),
                r.stars(), r.sort(), r.page(), r.size());
    }

    private Stay stay(Hotel hotel, RoomType room, List<String> nights, Map<String, Integer> booked) {
        Map<String, Integer> bookedByNight = new HashMap<>();
        for (String night : nights) {
            bookedByNight.put(night, booked.getOrDefault(
                    hotel.getId() + "|" + roomKey(room.getName()) + "|" + night, 0));
        }
        return new Stay(hotel, room, nights, bookedByNight, priceEngine.stay(room, nights, bookedByNight));
    }

    Stay stay(String hotelId, String roomName, LocalDate checkIn, LocalDate checkOut) {
        checkDates(checkIn, checkOut);
        Hotel hotel = findOpen(hotelId);
        RoomType room = hotel.getRoomTypes().stream()
                .filter(r -> roomKey(r.getName()).equals(roomKey(roomName))).findFirst()
                .orElseThrow(() -> badRequest("This hotel does not offer room type " + roomName));
        List<String> nights = stayNights(checkIn, checkOut);
        return stay(hotel, room, nights, roomInventory.findBookedRooms(List.of(hotelId), nights));
    }

    public PriceHistoryResponse priceHistory(String id, String roomName, LocalDate night) {
        Stay stay = stay(id, roomName, night, night.plusDays(1));
        return priceHistory.history(PriceHistoryServices.roomItem(id, roomKey(roomName), night.toString()),
                stay.room().getPricePerNight(), stay.quote().price());
    }

    // Remembers the new price of each night if these booked rooms changed it.
    void recordBookedRooms(Stay before, int rooms) {
        for (String night : before.nights()) {
            record(before, night, 0, rooms, "Rooms were booked");
        }
    }

    // Call it after the rooms came back.
    void recordFreedRooms(String hotelId, String roomKey, List<String> nights, int rooms) {
        Hotel hotel = hotelRepositary.findById(hotelId).orElse(null);
        if (hotel == null) {
            return;
        }
        Map<String, Integer> booked = roomInventory.findBookedRooms(List.of(hotelId), nights);
        hotel.getRoomTypes().stream().filter(room -> roomKey(room.getName()).equals(roomKey)).findFirst()
                .ifPresent(room -> {
                    Stay after = stay(hotel, room, nights, booked);
                    nights.forEach(night -> record(after, night, rooms, 0, "Rooms became free"));
                });
    }

    // The two numbers are added to the rooms booked now, to get the old and the new situation.
    private void record(Stay stay, String night, int oldChange, int newChange, String reason) {
        int booked = stay.bookedRooms().getOrDefault(night, 0);
        priceHistory.record(
                PriceHistoryServices.roomItem(stay.hotel().getId(), roomKey(stay.room().getName()), night),
                priceEngine.stay(stay.room(), List.of(night), Map.of(night, booked + oldChange)).price(),
                priceEngine.stay(stay.room(), List.of(night), Map.of(night, booked + newChange)).price(), reason);
    }

    public List<RoomOfferResponse> rooms(String id, LocalDate checkIn, LocalDate checkOut) {
        checkDates(checkIn, checkOut);
        Hotel hotel = findOpen(id);
        List<String> nights = stayNights(checkIn, checkOut);
        Map<String, Integer> booked = roomInventory.findBookedRooms(List.of(id), nights);
        return hotel.getRoomTypes().stream().map(room -> stay(hotel, room, nights, booked))
                .map(stay -> new RoomOfferResponse(
                        stay.room().getName(), stay.room().getCapacity(), stay.room().getImages(),
                        stay.room().getTotalRooms(), stay.freeRooms(), stay.quote().getStandardPrice(),
                        stay.averageNight(), stay.quote().price(), stay.quote().getAdjustments()))
                .toList();
    }

    static List<String> stayNights(LocalDate checkIn, LocalDate checkOut) {
        List<String> nights = new ArrayList<>();
        for (LocalDate day = checkIn; day.isBefore(checkOut); day = day.plusDays(1)) {
            nights.add(day.toString());
        }
        return nights;
    }

    static String roomKey(String roomName) {
        return roomName.trim().toLowerCase(Locale.ROOT);
    }

    private boolean roomMatches(RoomType room, HotelSearchRequest request) {
        if (room.getCapacity() < request.guests()) {
            return false;
        }
        if (request.minPrice() != null && room.getPricePerNight().compareTo(request.minPrice()) < 0) {
            return false;
        }
        return request.maxPrice() == null || room.getPricePerNight().compareTo(request.maxPrice()) <= 0;
    }

    public HotelResponse getPublic(String id) {
        return HotelResponse.from(findOpen(id));
    }

    // Hidden and deleted hotels are left out.
    List<HotelResponse> allOpen(List<String> ids) {
        return ids.isEmpty() ? List.of() : hotelRepositary.findAllById(ids).stream()
                .filter(Hotel::isActive).map(HotelResponse::from).toList();
    }

    public HotelResponse create(HotelRequest request) {
        return save(copy(request, new Hotel()));
    }

    public HotelResponse update(String id, HotelRequest request) {
        return save(copy(request, findOrThrow(id)));
    }

    public HotelResponse setActive(String id, boolean active) {
        Hotel hotel = findOrThrow(id);
        hotel.setActive(active);
        return save(hotel);
    }

    static void checkDates(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null && checkOut == null) {
            return;
        }
        if (checkIn == null || checkOut == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose both check-in and check-out dates");
        }
        if (checkIn.isBefore(LocalDate.now(FlightSearchRepositary.INDIA))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Check-in date cannot be in the past");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Check-out date must be after check-in date");
        }
        if (checkOut.isAfter(checkIn.plusDays(MAX_NIGHTS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A stay can be at most " + MAX_NIGHTS + " nights");
        }
    }

    private Hotel copy(HotelRequest request, Hotel hotel) {
        Set<String> names = new HashSet<>();
        List<RoomType> rooms = request.roomTypes().stream().map(room -> {
            if (!names.add(roomKey(room.name()))) {
                throw badRequest("Each room type needs a different name");
            }
            return new RoomType(room.name().trim(), room.pricePerNight(), room.capacity(),
                    room.totalRooms(), orEmpty(room.images()));
        }).toList();

        hotel.setName(request.name().trim());
        hotel.setCity(request.city().trim());
        hotel.setCityKey(request.city().trim().toLowerCase(Locale.ROOT));
        hotel.setAddress(request.address().trim());
        hotel.setDescription(request.description());
        hotel.setStarRating(request.starRating());
        hotel.setAmenities(orEmpty(request.amenities()));
        hotel.setImages(orEmpty(request.images()));
        hotel.setRoomTypes(rooms);
        hotel.setLowestPrice(rooms.stream().map(RoomType::getPricePerNight).min(BigDecimal::compareTo).orElseThrow());
        return hotel;
    }

    private List<String> orEmpty(List<String> values) {
        return values == null ? List.of() : values;
    }

    private HotelResponse save(Hotel hotel) {
        try {
            return HotelResponse.from(hotelRepositary.save(hotel));
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This city already has a hotel with that name");
        }
    }

    // Hidden hotels look the same as missing ones.
    private Hotel findOpen(String id) {
        Hotel hotel = findOrThrow(id);
        if (!hotel.isActive()) {
            throw notFound();
        }
        return hotel;
    }

    private Hotel findOrThrow(String id) {
        return hotelRepositary.findById(id).orElseThrow(this::notFound);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Hotel not found");
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
