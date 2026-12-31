package com.makemytrip.demo.services;

import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.PriceQuote;
import com.makemytrip.demo.models.RoomType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PriceEngineTests {

    private final PriceEngine engine = new PriceEngine(20, 10, 10, 25);

    @Test
    void anOrdinaryDayWithEmptySeatsCostsTheStandardPrice() {
        PriceQuote quote = flight("2027-02-10T06:00:00Z", 100, 100);
        assertThat(quote.price()).isEqualByComparingTo("5000");
        assertThat(quote.getAdjustments()).isEmpty();
    }

    @Test
    void aHolidayAddsTwentyPercent() {
        PriceQuote quote = flight("2027-01-26T06:00:00Z", 100, 100);
        assertThat(quote.price()).isEqualByComparingTo("6000");
        assertThat(quote.getAdjustments()).hasSize(1);
        assertThat(quote.getAdjustments().get(0).getLabel()).isEqualTo("Holiday or peak dates (+20%)");
        assertThat(quote.getAdjustments().get(0).getAmount()).isEqualByComparingTo("1000");
    }

    // 19:00 UTC on 25 January is already 26 January in India.
    @Test
    void theHolidayIsADayInIndia() {
        assertThat(flight("2027-01-25T19:00:00Z", 100, 100).price()).isEqualByComparingTo("6000");
        assertThat(flight("2027-01-26T19:00:00Z", 100, 100).price()).isEqualByComparingTo("5000");
    }

    @ParameterizedTest
    @CsvSource({"51,5000", "50,5500", "21,5500", "20,6250", "0,6250"})
    void thePriceRisesAsSeatsSell(int seatsLeft, String price) {
        assertThat(flight("2027-02-10T06:00:00Z", 100, seatsLeft).price()).isEqualByComparingTo(price);
    }

    // Percentages are added together, not multiplied, so people can check the bill.
    @Test
    void aBusyHolidayAddsBothPercentages() {
        PriceQuote quote = flight("2027-01-26T06:00:00Z", 100, 10);
        assertThat(quote.price()).isEqualByComparingTo("7250");
        assertThat(quote.getAdjustments()).extracting("label")
                .containsExactly("Holiday or peak dates (+20%)", "Almost full (+25%)");
    }

    @ParameterizedTest
    @CsvSource({"2026-12-19,0", "2026-12-20,20", "2027-01-05,20", "2027-01-06,0", "2027-08-15,20", "2027-10-29,20",
            "2027-04-30,0", "2027-05-01,10", "2027-06-15,10", "2027-06-16,0"})
    void peakDates(LocalDate date, int percent) {
        assertThat(engine.calendarPercent(date)).isEqualTo(percent);
    }

    @Test
    void theFareCalendarSaysWhyADayCostsMore() {
        assertThat(engine.calendarNote(LocalDate.of(2027, 1, 26))).isEqualTo("Holiday or peak dates (+20%)");
        assertThat(engine.calendarNote(LocalDate.of(2027, 5, 10))).isEqualTo("Summer season (+10%)");
        assertThat(engine.calendarNote(LocalDate.of(2027, 2, 10))).isNull();
    }

    // Two ordinary nights and one holiday night
    @Test
    void aStayIsPricedNightByNight() {
        RoomType room = new RoomType("Deluxe", new BigDecimal("3000.00"), 2, 10, List.of());
        List<String> nights = List.of("2027-01-24", "2027-01-25", "2027-01-26");
        PriceQuote quote = engine.stay(room, nights, Map.of("2027-01-25", 8));
        // 9000 + 600 (holiday night) + 750 (one almost full night)
        assertThat(quote.price()).isEqualByComparingTo("10350");
        assertThat(quote.getAdjustments()).extracting("label")
                .containsExactly("Holiday or peak dates (+20%, 1 night)", "Almost full (+25%, 1 night)");
    }

    private PriceQuote flight(String departure, int seats, int left) {
        Flight flight = new Flight();
        flight.setDepartureTime(Instant.parse(departure));
        return engine.flight(flight, new Cabin(CabinType.ECONOMY, new BigDecimal("5000.00"), seats, left));
    }
}
