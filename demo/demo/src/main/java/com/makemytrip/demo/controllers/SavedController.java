package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.SavedItemResponse;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.services.SavedServices;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The hotels and flights a user marked with the heart
@RestController
@RequestMapping("/saved")
public class SavedController {

    private final SavedServices savedServices;

    public SavedController(SavedServices savedServices) {
        this.savedServices = savedServices;
    }

    @GetMapping
    public List<SavedItemResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return savedServices.mine(jwt.getSubject());
    }

    @PutMapping("/{type}/{targetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@AuthenticationPrincipal Jwt jwt, @PathVariable BookingType type, @PathVariable String targetId) {
        savedServices.save(jwt.getSubject(), type, targetId);
    }

    @DeleteMapping("/{type}/{targetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable BookingType type, @PathVariable String targetId) {
        savedServices.remove(jwt.getSubject(), type, targetId);
    }
}
