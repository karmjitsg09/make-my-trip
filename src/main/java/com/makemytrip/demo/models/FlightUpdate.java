package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

// A status that an admin set by hand
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlightUpdate {
    private Instant at;
    private FlightStatus status;
    private int delayMinutes;
    private String reason;
}
