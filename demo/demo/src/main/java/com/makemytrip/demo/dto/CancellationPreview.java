package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.RefundRule;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

// What the user sees before confirming a cancellation.
public record CancellationPreview(
        BigDecimal paidAmount,
        BigDecimal refundAmount,
        int percent,
        RefundRule rule,
        Instant expectedBy,
        List<Rule> rules
) {
    public record Rule(RefundRule rule, int percent, String text) {
    }

    public static List<Rule> allRules() {
        return Arrays.stream(RefundRule.values())
                .map(r -> new Rule(r, r.getPercent(), r.getText()))
                .toList();
    }
}
