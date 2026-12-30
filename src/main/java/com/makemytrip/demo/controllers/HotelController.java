package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.HotelResponse;
import com.makemytrip.demo.dto.HotelSearchRequest;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.PriceHistoryResponse;
import com.makemytrip.demo.dto.RoomOfferResponse;
import com.makemytrip.demo.services.HotelServices;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

// Open to everyone, including visitors who are not logged in.
@RestController
@RequestMapping("/hotels")
public class HotelController {

    private final HotelServices hotelServices;

    public HotelController(HotelServices hotelServices) {
        this.hotelServices = hotelServices;
    }

    @GetMapping
    public PageResponse<HotelResponse> search(@Valid @ModelAttribute HotelSearchRequest request) {
        return hotelServices.search(request);
    }

    @GetMapping("/{id}")
    public HotelResponse get(@PathVariable String id) {
        return hotelServices.getPublic(id);
    }

    @GetMapping("/{id}/rooms")
    public List<RoomOfferResponse> rooms(@PathVariable String id,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
        return hotelServices.rooms(id, checkIn, checkOut);
    }

    // The price of one room for one night
    @GetMapping("/{id}/price-history")
    public PriceHistoryResponse priceHistory(@PathVariable String id, @RequestParam String room,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return hotelServices.priceHistory(id, room, date);
    }
}
