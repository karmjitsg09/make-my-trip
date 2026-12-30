package com.makemytrip.demo.models;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

// One flight that one user follows
@Data
@NoArgsConstructor
@Document(collection = "TrackedFlights")
public class TrackedFlight {
    // "user id|flight id", so nobody can follow the same flight twice.
    @Id
    private String id;
    private String userId;

    // "DEMO" for the demo flight
    private String flightId;
    private Instant startedAt;

    // Updates after this time are new for the user.
    private Instant seenAt;

    // MongoDB deletes it by itself after this time.
    private Instant expiresAt;
}
