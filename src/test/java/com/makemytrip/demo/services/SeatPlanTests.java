package com.makemytrip.demo.services;

import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.SeatKind;
import com.makemytrip.demo.services.SeatPlan.Seat;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SeatPlanTests {

    @Test
    void economyHasThreeSeatsOnEachSideAndStartsAtRow21() {
        List<Seat> seats = SeatPlan.seats(CabinType.ECONOMY, 120);
        assertThat(seats).hasSize(120);
        assertThat(seats.get(0).number()).isEqualTo("21A");
        assertThat(seats.get(119).number()).isEqualTo("40F");
        assertThat(seats.subList(0, 6)).extracting(Seat::position)
                .containsExactly("WINDOW", "MIDDLE", "AISLE", "AISLE", "MIDDLE", "WINDOW");
    }

    @Test
    void businessHasTwoSeatsOnEachSideAndNoExtraCost() {
        List<Seat> seats = SeatPlan.seats(CabinType.BUSINESS, 12);
        assertThat(seats.get(4).number()).isEqualTo("2A");
        assertThat(seats.subList(0, 4)).extracting(Seat::position).containsExactly("WINDOW", "AISLE", "AISLE", "WINDOW");
        assertThat(seats).allMatch(s -> s.fee().signum() == 0);
    }

    @Test
    void betterEconomySeatsCostMore() {
        List<Seat> seats = SeatPlan.seats(CabinType.ECONOMY, 120);
        assertThat(kind(seats, "21A")).isEqualTo(SeatKind.EXTRA_LEGROOM);
        assertThat(kind(seats, "22A")).isEqualTo(SeatKind.PREFERRED);
        assertThat(kind(seats, "25A")).isEqualTo(SeatKind.STANDARD);
        assertThat(kind(seats, "31A")).isEqualTo(SeatKind.EXTRA_LEGROOM);
        assertThat(SeatKind.EXTRA_LEGROOM.getFee()).isGreaterThan(SeatKind.PREFERRED.getFee());
        assertThat(SeatKind.STANDARD.getFee()).isZero();
    }

    // The database remembers sold seats by number, so adding seats must never rename the old ones.
    @Test
    void addingSeatsKeepsTheOldNumbers() {
        Set<String> before = numbers(100);
        Set<String> after = numbers(130);
        assertThat(after).hasSize(130).containsAll(before);
    }

    private Set<String> numbers(int total) {
        return new HashSet<>(SeatPlan.seats(CabinType.ECONOMY, total).stream().map(Seat::number).toList());
    }

    private SeatKind kind(List<Seat> seats, String number) {
        return seats.stream().filter(s -> s.number().equals(number)).findFirst().orElseThrow().kind();
    }
}
