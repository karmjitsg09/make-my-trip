package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Review;
import com.makemytrip.demo.models.ReviewReply;

import java.time.Instant;
import java.util.List;

// Never includes user ids, the booking id, or who voted and reported.
public record ReviewResponse(
        String id,
        BookingType type,
        String targetId,
        String targetName,
        String authorName,
        int rating,
        String text,
        List<String> photoIds,
        Instant createdAt,
        int helpfulCount,
        List<Reply> replies,
        boolean demo,
        boolean removed,
        boolean mine,
        boolean helpfulByMe,
        boolean reportedByMe
) {
    public record Reply(String replyId, String authorName, String text, Instant createdAt) {
        static Reply from(ReviewReply r) {
            return new Reply(r.getReplyId(), r.getAuthorName(), r.getText(), r.getCreatedAt());
        }
    }

    // userId is the person asking, or null for a visitor who is not logged in.
    public static ReviewResponse from(Review r, String userId) {
        return new ReviewResponse(
                r.getId(), r.getType(), r.getTargetId(), r.getTargetName(), r.getAuthorName(),
                r.getRating(), r.getText(), r.getPhotoIds(), r.getCreatedAt(), r.getHelpfulCount(),
                r.getReplies().stream().map(Reply::from).toList(),
                r.isDemo(), r.isRemoved(),
                r.getUserId().equals(userId),
                r.getHelpfulBy().contains(userId),
                r.getFlags().stream().anyMatch(f -> f.getUserId().equals(userId))
        );
    }
}
