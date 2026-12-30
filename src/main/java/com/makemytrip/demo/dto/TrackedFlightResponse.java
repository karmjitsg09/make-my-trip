package com.makemytrip.demo.dto;

// unseen is the number of important updates since the user last looked.
public record TrackedFlightResponse(FlightStatusResponse flight, long unseen) {
}
