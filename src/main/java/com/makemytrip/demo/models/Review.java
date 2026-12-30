package com.makemytrip.demo.models;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@Document(collection = "Reviews")
public class Review {
    @Id
    private String id;

    // A unique index on this allows only one review for each booking.
    private String bookingId;
    private String userId;
    private String authorName;

    // A hotel's id, or a flight number such as NLG101. Each dated flight flies only once,
    // so its reviews belong to the flight number.
    private BookingType type;
    private String targetId;
    private String targetName;

    private int rating;
    private String text;
    private List<String> photoIds = new ArrayList<>();
    private Instant createdAt;

    // Who found it helpful. The count is saved too, so reviews can be sorted by it.
    private List<String> helpfulBy = new ArrayList<>();
    private int helpfulCount;

    private List<ReviewReply> replies = new ArrayList<>();

    private List<ReviewFlag> flags = new ArrayList<>();
    private boolean needsCheck;
    private boolean removed;
    private Instant moderatedAt;

    // A made-up sample, always labelled on the website.
    private boolean demo;
}
