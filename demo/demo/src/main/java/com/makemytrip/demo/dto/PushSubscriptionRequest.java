package com.makemytrip.demo.dto;

import com.makemytrip.demo.services.WebPush;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// The same shape as PushSubscription.toJSON() in the browser
public record PushSubscriptionRequest(
        @NotNull @Size(max = 1000) String endpoint,
        @NotNull @Valid Keys keys
) {
    // Their length is always the same: 65 and 16 bytes, written as text.
    public record Keys(
            @NotNull @Pattern(regexp = "B[A-Za-z0-9_-]{86}=?") String p256dh,
            @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{22}(==)?") String auth
    ) {
    }

    @AssertTrue(message = "This is not a known notification service")
    public boolean isKnownService() {
        return endpoint == null || WebPush.isPushService(endpoint);
    }
}
