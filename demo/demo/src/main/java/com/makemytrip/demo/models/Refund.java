package com.makemytrip.demo.models;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

// Saved inside the cancelled booking.
@Data
@NoArgsConstructor
public class Refund {
    private RefundStatus status;
    private RefundRule rule;

    // Saved with the refund, so changing a rule later never changes old refunds.
    private int percent;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal amount;

    private String refundId;
    private Instant expectedBy;
    private Instant processedAt;
    private Instant completedAt;

    // When the background job should look at this refund again.
    private Instant nextStepAt;
}
