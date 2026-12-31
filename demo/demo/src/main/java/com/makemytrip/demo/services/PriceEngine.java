package com.makemytrip.demo.services;

import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.PriceLine;
import com.makemytrip.demo.models.PriceQuote;
import com.makemytrip.demo.models.RoomType;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Works out today's price from the standard price. The rules:
//   holiday or peak dates   +20%
//   summer season           +10%
//   half of it is sold      +10%
//   80% of it is sold       +25% (instead of the +10%)
// The percentages are added together and always use the standard price, so the bill is easy to check.
@Component
public class PriceEngine {

    private record Rule(String label, int percent) {
    }

    private final Rule peak;
    private final Rule summer;
    private final Rule busy;
    private final Rule almostFull;

    public PriceEngine(
            @Value("${app.pricing.holiday-percent:20}") int holidayPercent,
            @Value("${app.pricing.season-percent:10}") int seasonPercent,
            @Value("${app.pricing.busy-percent:10}") int busyPercent,
            @Value("${app.pricing.almost-full-percent:25}") int almostFullPercent
    ) {
        this.peak = new Rule("Holiday or peak dates", holidayPercent);
        this.summer = new Rule("Summer season", seasonPercent);
        this.busy = new Rule("Selling fast", busyPercent);
        this.almostFull = new Rule("Almost full", almostFullPercent);
    }

    public PriceQuote flight(Flight flight, Cabin cabin) {
        LocalDate date = flight.getDepartureTime().atZone(FlightSearchRepositary.INDIA).toLocalDate();
        int sold = cabin.getTotalSeats() - cabin.getAvailableSeats();
        List<PriceLine> adjustments = new ArrayList<>();
        for (Rule rule : rules(date, sold, cabin.getTotalSeats())) {
            adjustments.add(new PriceLine(text(rule),
                    percentOf(cabin.getPrice(), rule.percent())));
        }
        return new PriceQuote(twoDecimals(cabin.getPrice()), 1, adjustments);
    }

    // bookedRooms has the number of booked rooms for each night. A missing night means 0.
    public PriceQuote stay(RoomType room, List<String> nights, Map<String, Integer> bookedRooms) {
        List<Rule> used = new ArrayList<>();
        for (String night : nights) {
            used.addAll(rules(LocalDate.parse(night), bookedRooms.getOrDefault(night, 0), room.getTotalRooms()));
        }
        List<PriceLine> adjustments = new ArrayList<>();
        for (Rule rule : List.of(peak, summer, busy, almostFull)) {
            long count = used.stream().filter(rule::equals).count();
            if (count > 0) {
                adjustments.add(new PriceLine(
                        "%s (+%d%%, %d night%s)".formatted(rule.label(), rule.percent(), count, count == 1 ? "" : "s"),
                        percentOf(room.getPricePerNight(), rule.percent()).multiply(BigDecimal.valueOf(count))));
            }
        }
        return new PriceQuote(twoDecimals(room.getPricePerNight()), nights.size(), adjustments);
    }

    // Why every flight costs more on this date. Null on ordinary days.
    String calendarNote(LocalDate date) {
        return rules(date, 0, 1).stream().map(this::text).findFirst().orElse(null);
    }

    private String text(Rule rule) {
        return rule.label() + " (+" + rule.percent() + "%)";
    }

    int calendarPercent(LocalDate date) {
        return rules(date, 0, 1).stream().mapToInt(Rule::percent).sum();
    }

    private List<Rule> rules(LocalDate date, int sold, int total) {
        List<Rule> rules = new ArrayList<>();
        if (TravelCalendar.isPeak(date)) {
            rules.add(peak);
        } else if (TravelCalendar.isSummer(date)) {
            rules.add(summer);
        }
        if (sold * 100 >= total * 80) {
            rules.add(almostFull);
        } else if (sold * 100 >= total * 50) {
            rules.add(busy);
        }
        rules.removeIf(rule -> rule.percent() == 0);
        return rules;
    }

    private BigDecimal percentOf(BigDecimal price, int percent) {
        return price.multiply(BigDecimal.valueOf(percent)).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal twoDecimals(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP);
    }
}
