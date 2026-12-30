package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.PriceFreezeRequest;
import com.makemytrip.demo.dto.PriceFreezeResponse;
import com.makemytrip.demo.services.PriceFreezeServices;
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

@RestController
@RequestMapping("/price-freezes")
public class PriceFreezeController {

    private final PriceFreezeServices priceFreezeServices;

    public PriceFreezeController(PriceFreezeServices priceFreezeServices) {
        this.priceFreezeServices = priceFreezeServices;
    }

    @GetMapping
    public List<PriceFreezeResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return priceFreezeServices.mine(jwt.getSubject());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PriceFreezeResponse freeze(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PriceFreezeRequest request) {
        return priceFreezeServices.freeze(jwt.getSubject(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        priceFreezeServices.remove(jwt.getSubject(), id);
    }
}
