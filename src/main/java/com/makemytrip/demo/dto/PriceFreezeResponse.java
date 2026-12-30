package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.PriceFreeze;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceFreezeResponse(
        String id,
        BookingType type,
        String targetId,
        String option,
        String checkIn,
        String checkOut,
        String title,
        BigDecimal price,
        Instant expiresAt
) {
    public static PriceFreezeResponse from(PriceFreeze f) {
        return new PriceFreezeResponse(f.getId(), f.getType(), f.getTargetId(), f.getOption(), f.getCheckIn(),
                f.getCheckOut(), f.getTitle(), f.getQuote().price(), f.getExpiresAt());
    }
}
