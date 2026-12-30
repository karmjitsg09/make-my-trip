package com.makemytrip.demo.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

// Sent as a form, not JSON, because it can carry photos.
public record ReviewForm(
        @NotNull(message = "Choose from 1 to 5 stars")
        @Min(value = 1, message = "Choose from 1 to 5 stars")
        @Max(value = 5, message = "Choose from 1 to 5 stars")
        Integer rating,
        @NotNull(message = "Write a few words about your trip")
        @Size(min = 10, max = 2000, message = "Write from 10 to 2,000 characters")
        String text,
        @Size(max = 4, message = "Add at most 4 photos")
        List<MultipartFile> photos
) {
    public ReviewForm {
        text = text == null ? null : text.trim();
        photos = photos == null ? List.of() : photos.stream().filter(p -> p != null && !p.isEmpty()).toList();
    }
}
