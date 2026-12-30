package com.makemytrip.demo.dto;

import java.util.List;

public record RecommendationResponse(
        String type,
        String id,
        String title,
        String city,
        String text,
        String image,
        // Only for destinations with an airport
        String fromCode,
        String toCode,
        String headline,
        // The answer to "Why this recommendation?"
        List<String> why,
        boolean markedHelpful
) {
}
