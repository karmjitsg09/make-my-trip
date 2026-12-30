package com.makemytrip.demo.dto;

import jakarta.validation.constraints.NotBlank;

public record TrackRequest(@NotBlank(message = "Choose a flight") String flightId) {
}
