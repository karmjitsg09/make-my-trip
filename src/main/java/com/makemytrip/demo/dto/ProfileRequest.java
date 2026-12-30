package com.makemytrip.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Email, password and role are intentionally absent, so they cannot be changed here.
public record ProfileRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 50, message = "First name must be at most 50 characters")
        String firstname,

        @Size(max = 50, message = "Last name must be at most 50 characters")
        String lastname,

        @Pattern(regexp = "|\\s*\\+?[0-9][0-9 -]{5,18}\\s*", message = "Use 6 to 19 numbers, for example +91 98765 43210")
        String phoneNumber
) {
}
