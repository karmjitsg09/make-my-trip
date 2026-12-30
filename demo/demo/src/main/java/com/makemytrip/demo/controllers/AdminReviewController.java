package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.FlaggedReviewResponse;
import com.makemytrip.demo.dto.ModerationRequest;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.services.ReviewServices;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/reviews")
public class AdminReviewController {

    private final ReviewServices reviewServices;

    public AdminReviewController(ReviewServices reviewServices) {
        this.reviewServices = reviewServices;
    }

    @GetMapping("/flagged")
    public PageResponse<FlaggedReviewResponse> flagged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return reviewServices.flagged(page, size);
    }

    @PostMapping("/{id}/moderation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moderate(@PathVariable String id, @Valid @RequestBody ModerationRequest request) {
        reviewServices.moderate(id, request.action() == ModerationRequest.Action.REMOVE);
    }

    @DeleteMapping("/{id}/replies/{replyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeReply(@PathVariable String id, @PathVariable String replyId) {
        reviewServices.removeReply(id, replyId);
    }
}
