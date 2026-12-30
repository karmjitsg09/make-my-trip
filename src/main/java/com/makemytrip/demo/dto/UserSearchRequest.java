package com.makemytrip.demo.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserSearchRequest(
        @Size(max = 60, message = "Search must be at most 60 characters")
        String search,

        @Pattern(regexp = "|USER|ADMIN", message = "Role must be USER or ADMIN")
        String role,

        @Min(value = 0, message = "Page cannot be negative")
        @Max(value = 1000, message = "Page is too large")
        Integer page,

        @Min(value = 1, message = "Size must be at least 1")
        @Max(value = 50, message = "Size must be at most 50")
        Integer size
) {
    public UserSearchRequest {
        page = page == null ? 0 : page;
        size = size == null ? 10 : size;
    }
}
