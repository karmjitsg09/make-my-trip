package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.FlagReason;
import com.makemytrip.demo.models.Review;
import com.makemytrip.demo.models.ReviewFlag;

import java.util.List;

public record FlaggedReviewResponse(ReviewResponse review, List<FlagReason> reasons) {
    public static FlaggedReviewResponse from(Review review) {
        return new FlaggedReviewResponse(ReviewResponse.from(review, null),
                review.getFlags().stream().map(ReviewFlag::getReason).toList());
    }
}
