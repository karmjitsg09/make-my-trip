package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.BookingType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

// The price is intentionally absent: the server works it out.
public record PriceFreezeRequest(
        @NotNull(message = "Type is required")
        BookingType type,

        @NotBlank(message = "Choose a flight or hotel")
        String targetId,

        @NotBlank(message = "Choose a cabin or room")
        String option,

        // Only for hotels
        LocalDate checkIn,
        LocalDate checkOut
) {
}
