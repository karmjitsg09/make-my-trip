package com.makemytrip.demo.services;

import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.SeatKind;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// Works out the seats of a cabin from its size, so no seat list has to be stored.
// Every seat keeps its number when an admin adds more seats, because rows always start at the same number.
public final class SeatPlan {

    record Seat(String number, int row, String letter, String position, SeatKind kind) {
        BigDecimal fee() {
            return kind.getFee();
        }
    }

    private static final int EXIT_ROW = 10;

    private SeatPlan() {
    }

    static List<Seat> seats(CabinType cabin, int total) {
        String letters = letters(cabin);
        int half = letters.length() / 2;
        List<Seat> seats = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            int rowInCabin = i / letters.length();
            int column = i % letters.length();
            int row = firstRow(cabin) + rowInCabin;
            String letter = letters.substring(column, column + 1);
            seats.add(new Seat(row + letter, row, letter, position(column, half), kind(cabin, rowInCabin)));
        }
        return seats;
    }

    static String letters(CabinType cabin) {
        return cabin == CabinType.BUSINESS ? "ABCD" : "ABCDEF";
    }

    // Seat numbers are saved with their cabin, because a very large cabin could reach the next one's rows.
    public static String key(CabinType cabin, String number) {
        return cabin + ":" + number;
    }

    private static int firstRow(CabinType cabin) {
        return switch (cabin) {
            case BUSINESS -> 1;
            case PREMIUM_ECONOMY -> 11;
            case ECONOMY -> 21;
        };
    }

    private static String position(int column, int half) {
        if (column == 0 || column == half * 2 - 1) {
            return "WINDOW";
        }
        return column == half - 1 || column == half ? "AISLE" : "MIDDLE";
    }

    private static SeatKind kind(CabinType cabin, int rowInCabin) {
        if (cabin == CabinType.BUSINESS) {
            return SeatKind.STANDARD;
        }
        if (rowInCabin == 0 || rowInCabin == EXIT_ROW) {
            return SeatKind.EXTRA_LEGROOM;
        }
        return cabin == CabinType.ECONOMY && rowInCabin < 4 ? SeatKind.PREFERRED : SeatKind.STANDARD;
    }
}
