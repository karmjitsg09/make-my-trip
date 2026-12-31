package com.makemytrip.demo.models;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

// A hotel or flight that one user marked with the heart
@Data
@NoArgsConstructor
@Document(collection = "SavedItems")
public class SavedItem {
    // "user id|type|target id", so nothing is saved twice.
    @Id
    private String id;
    private String userId;
    private BookingType type;
    private String targetId;
    private String title;

    // For a flight, the city it goes to
    private String city;

    // The price on the day it was saved
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal price;
    private Instant savedAt;

    // The departure of a flight. MongoDB deletes it by itself after this time. Null for hotels.
    private Instant expiresAt;
}
