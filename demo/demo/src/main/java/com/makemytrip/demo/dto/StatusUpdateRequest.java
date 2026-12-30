package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.FlightStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusUpdateRequest(
        @NotNull(message = "Status is required")
        FlightStatus status,

        @Min(value = 0, message = "Delay cannot be negative")
        @Max(value = 1440, message = "Delay can be at most 1440 minutes")
        Integer delayMinutes,

        @Size(max = 200, message = "Reason must be at most 200 characters")
        String reason
) {
    public StatusUpdateRequest {
        delayMinutes = delayMinutes == null ? 0 : delayMinutes;
        reason = reason == null || reason.isBlank() ? null : reason.trim();
    }
}
