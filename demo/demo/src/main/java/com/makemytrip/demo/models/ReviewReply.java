package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReviewReply {
    // Not called "id", because MongoDB would save that name as "_id" inside a list.
    private String replyId;
    private String userId;
    private String authorName;
    private String text;
    private Instant createdAt;
}
