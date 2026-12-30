package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.PreferencesForm;
import com.makemytrip.demo.models.TravelPreferences;
import com.makemytrip.demo.repositaries.PreferencesRepositary;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The seat and room a traveller usually likes. Used to suggest choices in later bookings.
@RestController
@RequestMapping("/user/preferences")
public class PreferencesController {

    private final PreferencesRepositary preferencesRepositary;

    public PreferencesController(PreferencesRepositary preferencesRepositary) {
        this.preferencesRepositary = preferencesRepositary;
    }

    @GetMapping
    public PreferencesForm get(@AuthenticationPrincipal Jwt jwt) {
        return PreferencesForm.from(preferencesRepositary.findById(jwt.getSubject()).orElseGet(TravelPreferences::new));
    }

    @PutMapping
    public PreferencesForm save(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PreferencesForm form) {
        String room = form.roomTypeName() == null || form.roomTypeName().isBlank() ? null : form.roomTypeName().trim();
        return PreferencesForm.from(preferencesRepositary.save(
                new TravelPreferences(jwt.getSubject(), form.seatPosition(), form.cabinType(), room)));
    }
}
