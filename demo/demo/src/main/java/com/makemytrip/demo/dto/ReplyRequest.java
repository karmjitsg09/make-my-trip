package com.makemytrip.demo.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReplyRequest(
        @NotNull(message = "Write a reply")
        @Size(min = 2, max = 500, message = "Write from 2 to 500 characters")
        String text
) {
    public ReplyRequest {
        text = text == null ? null : text.trim();
    }
}
