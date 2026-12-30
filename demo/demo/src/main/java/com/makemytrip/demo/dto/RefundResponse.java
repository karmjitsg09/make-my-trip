package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.Refund;
import com.makemytrip.demo.models.RefundStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(
        RefundStatus status,
        BigDecimal amount,
        int percent,
        String ruleText,
        String refundId,
        Instant expectedBy,
        Instant processedAt,
        Instant completedAt
) {
    public static RefundResponse from(Refund r) {
        return r == null ? null : new RefundResponse(
                r.getStatus(), r.getAmount(), r.getPercent(), r.getRule().getText(),
                r.getRefundId(), r.getExpectedBy(), r.getProcessedAt(), r.getCompletedAt());
    }
}
