package com.makemytrip.demo.models;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

// A price that one user has locked for a limited time.
@Data
@NoArgsConstructor
@Document(collection = "PriceFreezes")
public class PriceFreeze {
    // Made from the user and the item, so freezing the same thing twice gives the same document.
    @Id
    private String id;
    private String userId;
    private BookingType type;
    private String targetId;

    // The cabin of a flight, or the room type of a hotel
    private String option;
    private String checkIn;
    private String checkOut;
    private String title;
    private PriceQuote quote;
    private Instant expiresAt;
}
