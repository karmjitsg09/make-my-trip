package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.FlightStatus;

import java.time.Instant;
import java.util.List;

public record FlightStatusResponse(
        String flightId,
        String flightNumber,
        String airline,
        String fromCode,
        String fromCity,
        String toCode,
        String toCity,
        Instant departureTime,
        Instant arrivalTime,
        Instant expectedDeparture,
        Instant expectedArrival,
        int delayMinutes,
        FlightStatus status,
        String title,
        String reason,
        // Newest first
        List<Update> updates,
        boolean demo
) {
    public record Update(Instant at, FlightStatus status, String title, String reason,
                         Instant expectedDeparture, Instant expectedArrival, boolean important) {
    }
}
