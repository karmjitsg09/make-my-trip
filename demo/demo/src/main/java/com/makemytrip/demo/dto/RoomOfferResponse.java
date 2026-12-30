package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.PriceLine;

import java.math.BigDecimal;
import java.util.List;

// One room type on the chosen dates, before taxes. stayPrice is one room for all nights,
// and pricePerNight is its average, because a holiday night can cost more than the others.
public record RoomOfferResponse(
        String name,
        int capacity,
        List<String> images,
        int totalRooms,
        int freeRooms,
        BigDecimal standardPrice,
        BigDecimal pricePerNight,
        BigDecimal stayPrice,
        List<PriceLine> adjustments
) {
}
