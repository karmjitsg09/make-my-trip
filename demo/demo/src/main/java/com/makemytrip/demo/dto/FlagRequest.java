package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.FlagReason;
import jakarta.validation.constraints.NotNull;

public record FlagRequest(@NotNull(message = "Choose a reason") FlagReason reason) {
}
