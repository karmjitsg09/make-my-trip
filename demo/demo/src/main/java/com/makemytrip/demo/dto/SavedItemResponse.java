package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.SavedItem;

import java.math.BigDecimal;
import java.time.Instant;

// priceNow is null when it is hidden, cancelled or sold out.
public record SavedItemResponse(
        BookingType type,
        String targetId,
        String title,
        String city,
        String image,
        // Only for flights
        Instant departureTime,
        // The cheapest cabin with a free seat, only for flights
        CabinType cabin,
        BigDecimal savedPrice,
        BigDecimal priceNow
) {
    public static SavedItemResponse from(SavedItem item, String image, CabinType cabin, BigDecimal priceNow) {
        return new SavedItemResponse(item.getType(), item.getTargetId(), item.getTitle(), item.getCity(), image,
                item.getExpiresAt(), cabin, item.getPrice(), priceNow);
    }
}
