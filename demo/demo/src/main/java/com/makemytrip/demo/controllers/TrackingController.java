package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.TrackRequest;
import com.makemytrip.demo.dto.TrackedFlightResponse;
import com.makemytrip.demo.services.FlightStatusServices;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The flights a user follows. The website asks for them again and again to show live updates.
@RestController
@RequestMapping("/tracking")
public class TrackingController {

    private final FlightStatusServices flightStatusServices;

    public TrackingController(FlightStatusServices flightStatusServices) {
        this.flightStatusServices = flightStatusServices;
    }

    @GetMapping
    public List<TrackedFlightResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return flightStatusServices.tracked(jwt.getSubject());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TrackedFlightResponse track(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TrackRequest request) {
        return flightStatusServices.track(jwt.getSubject(), request.flightId());
    }

    @PostMapping("/demo")
    @ResponseStatus(HttpStatus.CREATED)
    public TrackedFlightResponse startDemo(@AuthenticationPrincipal Jwt jwt) {
        return flightStatusServices.startDemo(jwt.getSubject());
    }

    @PostMapping("/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void seen(@AuthenticationPrincipal Jwt jwt) {
        flightStatusServices.markSeen(jwt.getSubject());
    }

    @DeleteMapping("/{flightId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stop(@AuthenticationPrincipal Jwt jwt, @PathVariable String flightId) {
        flightStatusServices.stopTracking(jwt.getSubject(), flightId);
    }
}
