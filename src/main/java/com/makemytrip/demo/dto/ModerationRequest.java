package com.makemytrip.demo.dto;

import jakarta.validation.constraints.NotNull;

public record ModerationRequest(@NotNull(message = "Choose keep or remove") Action action) {
    public enum Action {
        KEEP, REMOVE
    }
}
