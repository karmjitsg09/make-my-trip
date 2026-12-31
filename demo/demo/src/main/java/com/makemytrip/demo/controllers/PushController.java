package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.PushRemovalRequest;
import com.makemytrip.demo.dto.PushSubscriptionRequest;
import com.makemytrip.demo.services.PushServices;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// The browsers that get notifications when the website is closed
@RestController
@RequestMapping("/push")
public class PushController {

    private final PushServices pushServices;

    public PushController(PushServices pushServices) {
        this.pushServices = pushServices;
    }

    @GetMapping("/key")
    public Map<String, String> key() {
        return Map.of("publicKey", pushServices.publicKey());
    }

    @PostMapping("/subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PushSubscriptionRequest request) {
        pushServices.subscribe(jwt.getSubject(), request);
    }

    @DeleteMapping("/subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PushRemovalRequest request) {
        pushServices.unsubscribe(jwt.getSubject(), request.endpoint());
    }
}
