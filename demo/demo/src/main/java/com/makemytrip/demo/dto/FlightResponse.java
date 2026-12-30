package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

public record FlightResponse(
        String id,
        String flightNumber,
        String airline,
        String fromCode,
        String fromCity,
        String toCode,
        String toCity,
        Instant departureTime,
        Instant arrivalTime,
        long durationMinutes,
        BigDecimal basePrice,
        int totalSeats,
        int availableSeats,
        List<CabinOffer> cabins,
        // status is what an admin set. liveStatus and delayMinutes also know the news of the day.
        FlightStatus status,
        FlightStatus liveStatus,
        int delayMinutes,
        boolean active
) {
    public static FlightResponse from(Flight f, List<CabinOffer> cabins, FlightStatusResponse live) {
        return new FlightResponse(
                f.getId(), f.getFlightNumber(), f.getAirline(),
                f.getFromCode(), f.getFromCity(), f.getToCode(), f.getToCity(),
                f.getDepartureTime(), f.getArrivalTime(),
                Duration.between(f.getDepartureTime(), f.getArrivalTime()).toMinutes(),
                cabins.stream().map(CabinOffer::price).min(BigDecimal::compareTo).orElse(f.getBasePrice()),
                f.getCabins().stream().mapToInt(Cabin::getTotalSeats).sum(),
                f.getCabins().stream().mapToInt(Cabin::getAvailableSeats).sum(),
                cabins, f.getStatus(), live.status(), live.delayMinutes(), f.isActive()
        );
    }
}
