package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.BookingReviewResponse;
import com.makemytrip.demo.dto.FlagRequest;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.ReplyRequest;
import com.makemytrip.demo.dto.ReviewForm;
import com.makemytrip.demo.dto.ReviewResponse;
import com.makemytrip.demo.dto.ReviewSearchRequest;
import com.makemytrip.demo.dto.ReviewSummary;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.services.ReviewServices;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

// Reading reviews is open to everyone. Everything else needs a login (see SecurityConfig).
@RestController
public class ReviewController {

    private final ReviewServices reviewServices;

    public ReviewController(ReviewServices reviewServices) {
        this.reviewServices = reviewServices;
    }

    @GetMapping("/bookings/{id}/review")
    public BookingReviewResponse forBooking(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return reviewServices.forBooking(jwt.getSubject(), id);
    }

    @PostMapping(path = "/bookings/{id}/review", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReviewResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id,
            @Valid @ModelAttribute ReviewForm form
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewServices.create(jwt.getSubject(), id, form));
    }

    // A visitor has no token, so jwt can be null here.
    @GetMapping("/reviews")
    public PageResponse<ReviewResponse> search(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute ReviewSearchRequest request
    ) {
        return reviewServices.search(jwt == null ? null : jwt.getSubject(), request);
    }

    @GetMapping("/reviews/summaries")
    public List<ReviewSummary> summaries(@RequestParam BookingType type, @RequestParam List<String> targets) {
        return reviewServices.summaries(type, targets);
    }

    @GetMapping("/reviews/photos/{id}")
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        // Kept by the browser for only 10 minutes, so removed photos disappear soon.
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)))
                .body(reviewServices.photo(id));
    }

    @PostMapping("/reviews/{id}/helpful")
    public ReviewResponse helpful(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return reviewServices.setHelpful(jwt.getSubject(), id, true);
    }

    @DeleteMapping("/reviews/{id}/helpful")
    public ReviewResponse notHelpful(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return reviewServices.setHelpful(jwt.getSubject(), id, false);
    }

    @PostMapping("/reviews/{id}/replies")
    public ReviewResponse reply(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id,
            @Valid @RequestBody ReplyRequest request
    ) {
        return reviewServices.reply(jwt.getSubject(), id, request.text());
    }

    @PostMapping("/reviews/{id}/flag")
    public ReviewResponse flag(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id,
            @Valid @RequestBody FlagRequest request
    ) {
        return reviewServices.flag(jwt.getSubject(), id, request.reason());
    }
}
