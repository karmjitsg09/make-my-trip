package com.makemytrip.demo.dto;

// For the review page of one booking: the review, or whether one can be written and why not.
public record BookingReviewResponse(boolean canReview, String message, ReviewResponse review) {
}
