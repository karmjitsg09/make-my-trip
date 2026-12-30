package com.makemytrip.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record RecommendationFeedbackRequest(
        @NotNull(message = "Type is required")
        @Pattern(regexp = "HOTEL|DESTINATION", message = "Type must be HOTEL or DESTINATION")
        String type,

        @NotBlank(message = "Id is required")
        String id,

        @NotNull(message = "Say if it was helpful")
        Boolean helpful
) {
}
