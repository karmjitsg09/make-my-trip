package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.BookingType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ReviewSearchRequest(
        @NotNull(message = "Type must be FLIGHT or HOTEL")
        BookingType type,
        @NotBlank(message = "Say which hotel or flight number")
        String target,
        @Pattern(regexp = "helpful|newest|highest", message = "Sort must be helpful, newest or highest")
        String sort,
        @Min(value = 1, message = "Stars must be from 1 to 5")
        @Max(value = 5, message = "Stars must be from 1 to 5")
        Integer stars,
        Boolean withPhotos,
        @Min(value = 0, message = "Page cannot be negative")
        @Max(value = 1000, message = "Page is too large")
        Integer page,
        @Min(value = 1, message = "Size must be at least 1")
        @Max(value = 50, message = "Size must be at most 50")
        Integer size
) {
    public ReviewSearchRequest {
        sort = sort == null || sort.isBlank() ? "helpful" : sort;
        withPhotos = Boolean.TRUE.equals(withPhotos);
        page = page == null ? 0 : page;
        size = size == null ? 10 : size;
    }
}
