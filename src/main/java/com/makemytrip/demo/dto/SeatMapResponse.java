package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.SeatKind;

import java.math.BigDecimal;
import java.util.List;

public record SeatMapResponse(String flightId, List<CabinSeats> cabins) {

    // letters is "ABCDEF" or "ABCD". The aisle is in the middle.
    public record CabinSeats(CabinType type, String letters, int availableSeats, List<SeatView> seats) {
    }

    public record SeatView(String number, int row, String letter, String position, SeatKind kind,
                           BigDecimal fee, boolean taken) {
    }
}
