package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.FlightRequest;
import com.makemytrip.demo.dto.FlightResponse;
import com.makemytrip.demo.dto.FlightStatusResponse;
import com.makemytrip.demo.dto.StatusUpdateRequest;
import com.makemytrip.demo.services.FlightServices;
import com.makemytrip.demo.services.FlightStatusServices;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// SecurityConfig only lets ADMIN users reach /admin/**.
@RestController
@RequestMapping("/admin/flights")
public class AdminFlightController {

    private final FlightServices flightServices;
    private final FlightStatusServices flightStatusServices;

    public AdminFlightController(FlightServices flightServices, FlightStatusServices flightStatusServices) {
        this.flightServices = flightServices;
        this.flightStatusServices = flightStatusServices;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FlightResponse create(@Valid @RequestBody FlightRequest request) {
        return flightServices.create(request);
    }

    @PutMapping("/{id}")
    public FlightResponse update(@PathVariable String id, @Valid @RequestBody FlightRequest request) {
        return flightServices.update(id, request);
    }

    // Everyone who tracks the flight gets this as a notification.
    @PostMapping("/{id}/status")
    public FlightStatusResponse addUpdate(@PathVariable String id, @Valid @RequestBody StatusUpdateRequest request) {
        return flightStatusServices.addUpdate(id, request);
    }

    @PatchMapping("/{id}/activate")
    public FlightResponse activate(@PathVariable String id) {
        return flightServices.setActive(id, true);
    }

    @PatchMapping("/{id}/deactivate")
    public FlightResponse deactivate(@PathVariable String id) {
        return flightServices.setActive(id, false);
    }
}
