package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.RecommendationFeedbackRequest;
import com.makemytrip.demo.dto.RecommendationResponse;
import com.makemytrip.demo.services.RecommendationServices;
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

import java.util.List;

@RestController
@RequestMapping("/recommendations")
public class RecommendationController {

    private final RecommendationServices recommendationServices;

    public RecommendationController(RecommendationServices recommendationServices) {
        this.recommendationServices = recommendationServices;
    }

    @GetMapping
    public List<RecommendationResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return recommendationServices.suggest(jwt.getSubject());
    }

    @PostMapping("/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void feedback(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RecommendationFeedbackRequest request) {
        recommendationServices.saveFeedback(jwt.getSubject(), request);
    }

    // Brings back everything marked as "Not for me"
    @DeleteMapping("/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void showHiddenAgain(@AuthenticationPrincipal Jwt jwt) {
        recommendationServices.showHiddenAgain(jwt.getSubject());
    }
}
