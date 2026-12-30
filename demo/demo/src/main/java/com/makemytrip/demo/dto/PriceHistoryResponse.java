package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.PriceChange;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PriceHistoryResponse(BigDecimal currentPrice, List<Change> changes) {

    // sample is true for made-up history, which exists only with the demo data.
    public record Change(BigDecimal oldPrice, BigDecimal newPrice, String reason, Instant at, boolean sample) {
        public static Change from(PriceChange c) {
            return new Change(c.getOldPrice(), c.getNewPrice(), c.getReason(), c.getAt(), false);
        }
    }
}
