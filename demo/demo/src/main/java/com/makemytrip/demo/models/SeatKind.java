package com.makemytrip.demo.models;

import java.math.BigDecimal;

// The extra price is for one seat, before taxes.
public enum SeatKind {
    STANDARD("0"),
    PREFERRED("300"),
    EXTRA_LEGROOM("700");

    private final BigDecimal fee;

    SeatKind(String fee) {
        this.fee = new BigDecimal(fee);
    }

    public BigDecimal getFee() {
        return fee;
    }
}
