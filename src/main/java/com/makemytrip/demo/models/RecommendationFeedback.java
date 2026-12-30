package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

// One click on "Helpful" or "Not for me"
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "RecommendationFeedback")
public class RecommendationFeedback {
    // "user id|type|target id", so a second click replaces the first.
    @Id
    private String id;
    private String userId;
    private String type;
    private String targetId;
    private String city;
    private boolean helpful;
}
