package com.makemytrip.demo.dto;

import jakarta.validation.constraints.NotBlank;

public record PushRemovalRequest(@NotBlank String endpoint) {
}
