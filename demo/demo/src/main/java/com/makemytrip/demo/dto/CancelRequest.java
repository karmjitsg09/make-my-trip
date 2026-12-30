package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.CancelReason;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// refundAmount is the amount the user was shown. The server never pays it out;
// it only refuses to cancel if its own amount is now different.
public record CancelRequest(
        @NotNull(message = "Choose a reason")
        CancelReason reason,
        @NotNull(message = "The refund amount you were shown is required")
        BigDecimal refundAmount
) {
}
