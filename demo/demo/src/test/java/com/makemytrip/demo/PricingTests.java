package com.makemytrip.demo;

import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.PriceChange;
import com.makemytrip.demo.models.PriceFreeze;
import com.makemytrip.demo.models.PriceQuote;
import com.makemytrip.demo.models.RoomType;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.BookingAtomicRepositary;
import com.makemytrip.demo.repositaries.BookingRepositary;
import com.makemytrip.demo.repositaries.FlightInventoryRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import com.makemytrip.demo.repositaries.HotelRepositary;
import com.makemytrip.demo.repositaries.HotelSearchRepositary;
import com.makemytrip.demo.repositaries.PriceFreezeRepositary;
import com.makemytrip.demo.repositaries.PriceHistoryRepositary;
import com.makemytrip.demo.repositaries.RoomInventoryRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.services.JwtService;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"app.pricing.holiday-percent=20", "app.pricing.busy-percent=10",
        "app.pricing.almost-full-percent=25", "app.demo-data.enabled=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PricingTests {

    // Independence Day in a year far enough away for these tests
    private static final LocalDate HOLIDAY = LocalDate.of(LocalDate.now().getYear() + 1, 8, 15);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private MongoClient mongoClient;
    @MockitoBean
    private UserRepositary userRepositary;
    @MockitoBean
    private FlightRepositary flightRepositary;
    @MockitoBean
    private FlightSearchRepositary flightSearch;
    @MockitoBean
    private FlightInventoryRepositary flightInventory;
    @MockitoBean
    private HotelRepositary hotelRepositary;
    @MockitoBean
    private HotelSearchRepositary hotelSearch;
    @MockitoBean
    private RoomInventoryRepositary roomInventory;
    @MockitoBean
    private BookingRepositary bookingRepositary;
    @MockitoBean
    private BookingAtomicRepositary bookingAtomic;
    @MockitoBean
    private PriceFreezeRepositary priceFreezes;
    @MockitoBean
    private PriceHistoryRepositary priceHistory;

    private Flight flight;
    private Hotel hotel;

    @BeforeEach
    void setUp() {
        flight = flight("f1", "5000.00", 100, 52);
        hotel = new Hotel();
        hotel.setId("h1");
        hotel.setName("Sea View");
        hotel.setCity("Goa");
        hotel.setLowestPrice(new BigDecimal("3000.00"));
        hotel.setRoomTypes(List.of(new RoomType("Deluxe", new BigDecimal("3000.00"), 2, 10, List.of())));
        when(flightRepositary.findById("f1")).thenReturn(Optional.of(flight));
        when(hotelRepositary.findById("h1")).thenReturn(Optional.of(hotel));
        when(flightInventory.tryReserveSeats(anyString(), any(), anyInt())).thenReturn(true);
        when(roomInventory.tryReserveRoomNights(anyString(), anyString(), any(), anyInt(), anyInt())).thenReturn(true);
        when(roomInventory.findBookedRooms(any(), any())).thenReturn(Map.of());
        when(bookingRepositary.save(any())).thenAnswer(i -> i.getArgument(0));
        when(priceFreezes.save(any())).thenAnswer(i -> i.getArgument(0));
        when(priceFreezes.findById(anyString())).thenReturn(Optional.empty());
    }

    @Test
    void flightsShowTheLivePriceAndWhyItChanged() throws Exception {
        mockMvc.perform(get("/flights/f1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.cabins[0].standardPrice").value(5000))
                .andExpect(jsonPath("$.cabins[0].price").value(6000))
                .andExpect(jsonPath("$.cabins[0].adjustments[0].label").value("Holiday or peak dates (+20%)"))
                .andExpect(jsonPath("$.basePrice").value(6000));
    }

    // f2 has the higher standard price, but f1 is on a holiday, so today f1 costs more.
    @Test
    void searchSortsAndFiltersByTheLivePrice() throws Exception {
        Flight ordinary = flight("f2", "5500.00", 100, 100);
        ordinary.setDepartureTime(Instant.parse(HOLIDAY.getYear() + "-02-10T06:00:00Z"));
        ordinary.setArrivalTime(ordinary.getDepartureTime().plusSeconds(7200));
        when(flightSearch.findAllMatching(any())).thenReturn(new ArrayList<>(List.of(flight, ordinary)));

        mockMvc.perform(get("/flights?sort=price_asc")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value("f2")).andExpect(jsonPath("$.items[1].id").value("f1"));
        mockMvc.perform(get("/flights?sort=price_desc&size=1&page=1"))
                .andExpect(jsonPath("$.items[0].id").value("f2")).andExpect(jsonPath("$.totalItems").value(2));
        mockMvc.perform(get("/flights?maxPrice=5600"))
                .andExpect(jsonPath("$.totalItems").value(1)).andExpect(jsonPath("$.items[0].id").value("f2"));
        mockMvc.perform(get("/flights?minPrice=5600"))
                .andExpect(jsonPath("$.totalItems").value(1)).andExpect(jsonPath("$.items[0].id").value("f1"));
    }

    @Test
    void theFareCalendarShowsTheCheapestPriceOfEachDay() throws Exception {
        Flight cheaper = flight("f2", "4000.00", 100, 100);
        Flight nextDay = flight("f3", "4500.00", 100, 100);
        nextDay.setDepartureTime(nextDay.getDepartureTime().plusSeconds(86400));
        when(flightSearch.findFromDay(any(), any(), anyInt())).thenReturn(List.of(flight, cheaper, nextDay));

        String search = "/flights/fare-calendar?from=DEL&to=BOM&date=";
        mockMvc.perform(get(search + HOLIDAY)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$[3].date").value(HOLIDAY.toString()))
                .andExpect(jsonPath("$[3].price").value(4800)) // 4000 + 20%
                .andExpect(jsonPath("$[3].note").value("Holiday or peak dates (+20%)"))
                .andExpect(jsonPath("$[4].price").value(4500))
                .andExpect(jsonPath("$[4].note").isEmpty())
                .andExpect(jsonPath("$[0].price").isEmpty());

        // Days that are over are not shown.
        LocalDate today = LocalDate.now(FlightSearchRepositary.INDIA);
        mockMvc.perform(get(search + today)).andExpect(jsonPath("$[0].date").value(today.toString()))
                .andExpect(jsonPath("$.length()").value(7));
        mockMvc.perform(get(search + today.minusDays(1))).andExpect(status().isBadRequest());
        mockMvc.perform(get("/flights/fare-calendar?from=DEL&date=" + HOLIDAY)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/flights/fare-calendar?from=DEL&to=DEL&date=" + HOLIDAY)).andExpect(status().isBadRequest());
    }

    @Test
    void theBillListsEveryAdjustment() throws Exception {
        // 2 x 5000 + 2 x 1000 holiday = 12000, plus 12% tax
        bookFlight(2).andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceBreakdown.unitPrice").value(5000))
                .andExpect(jsonPath("$.priceBreakdown.lines[0].amount").value(2000))
                .andExpect(jsonPath("$.priceBreakdown.taxesAndFees").value(1440))
                .andExpect(jsonPath("$.totalAmount").value(13440));
    }

    // 48 of 100 seats are sold. Two more make it half full, which adds 10%.
    @Test
    void aBookingThatRaisesThePriceIsRemembered() throws Exception {
        bookFlight(1).andExpect(status().isCreated());
        verify(priceHistory, never()).save(any());
        bookFlight(2).andExpect(status().isCreated());
        ArgumentCaptor<PriceChange> saved = ArgumentCaptor.forClass(PriceChange.class);
        verify(priceHistory).save(saved.capture());
        assertThat(saved.getValue().getOldPrice()).isEqualByComparingTo("6000");
        assertThat(saved.getValue().getNewPrice()).isEqualByComparingTo("6500");
        assertThat(saved.getValue().getItem()).isEqualTo("FLIGHT|f1|ECONOMY");

        when(priceHistory.find("FLIGHT|f1|ECONOMY")).thenReturn(List.of(saved.getValue()));
        mockMvc.perform(get("/flights/f1/price-history?cabin=ECONOMY")).andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPrice").value(6000))
                .andExpect(jsonPath("$.changes[0].newPrice").value(6500))
                .andExpect(jsonPath("$.changes[0].sample").value(false));
        mockMvc.perform(get("/flights/f1/price-history?cabin=BUSINESS")).andExpect(status().isNotFound());
    }

    @Test
    void hotelStaysUseThePriceOfEachNight() throws Exception {
        // One ordinary night (3000) and one holiday night (3600)
        mockMvc.perform(get("/hotels/h1/rooms?checkIn=%s&checkOut=%s".formatted(HOLIDAY.minusDays(1), HOLIDAY.plusDays(1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].standardPrice").value(3000))
                .andExpect(jsonPath("$[0].stayPrice").value(6600))
                .andExpect(jsonPath("$[0].pricePerNight").value(3300))
                .andExpect(jsonPath("$[0].adjustments[0].amount").value(600));
        bookHotel().andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceBreakdown.baseAmount").value(6000))
                .andExpect(jsonPath("$.priceBreakdown.lines[0].label").value("Holiday or peak dates (+20%, 1 night)"))
                .andExpect(jsonPath("$.totalAmount").value(7392));
        mockMvc.perform(get("/hotels/h1/price-history?room=deluxe&date=" + HOLIDAY)).andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPrice").value(3600));
    }

    @Test
    void aFrozenPriceIsUsedForThatUserOnly() throws Exception {
        String body = freeze("{\"type\":\"FLIGHT\",\"targetId\":\"f1\",\"option\":\"ECONOMY\"}", "u1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price").value(6000))
                .andExpect(jsonPath("$.expiresAt").exists())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("u1");
        ArgumentCaptor<PriceFreeze> saved = ArgumentCaptor.forClass(PriceFreeze.class);
        verify(priceFreezes).save(saved.capture());
        when(priceFreezes.findById(saved.getValue().getId())).thenReturn(Optional.of(saved.getValue()));

        // The flight fills up: the price for everyone else is now 5000 + 20% + 25%.
        flight.getCabins().get(0).setAvailableSeats(5);
        bookFlight(1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceBreakdown.frozen").value(true))
                .andExpect(jsonPath("$.totalAmount").value(6720));
        mockMvc.perform(post("/bookings/flights").header("Authorization", token("u2"))
                        .contentType(MediaType.APPLICATION_JSON).content(flightBody(1)))
                .andExpect(jsonPath("$.priceBreakdown.frozen").value(false))
                .andExpect(jsonPath("$.totalAmount").value(8120));

        saved.getValue().setExpiresAt(Instant.now().minusSeconds(1));
        bookFlight(1).andExpect(jsonPath("$.totalAmount").value(8120));
    }

    @Test
    void aFreezeNeverMakesThePriceHigher() throws Exception {
        PriceFreeze old = new PriceFreeze();
        old.setQuote(new PriceQuote(new BigDecimal("9000.00"), 1, List.of()));
        old.setExpiresAt(Instant.now().plusSeconds(600));
        when(priceFreezes.findById(anyString())).thenReturn(Optional.of(old));
        bookFlight(1).andExpect(jsonPath("$.totalAmount").value(6720))
                .andExpect(jsonPath("$.priceBreakdown.frozen").value(false));
    }

    @Test
    void freezingHasLimits() throws Exception {
        freeze("{\"type\":\"FLIGHT\",\"targetId\":\"f1\",\"option\":\"ROOF\"}", "u1").andExpect(status().isBadRequest());
        freeze("{\"type\":\"HOTEL\",\"targetId\":\"h1\",\"option\":\"Deluxe\"}", "u1").andExpect(status().isBadRequest());
        freeze("{\"type\":\"FLIGHT\",\"targetId\":\"none\",\"option\":\"ECONOMY\"}", "u1").andExpect(status().isNotFound());
        mockMvc.perform(post("/price-freezes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        when(priceFreezes.countByUserIdAndExpiresAtAfter(any(), any())).thenReturn(3L);
        freeze("{\"type\":\"FLIGHT\",\"targetId\":\"f1\",\"option\":\"ECONOMY\"}", "u1").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You can freeze 3 prices at a time. Remove one first."));
        verify(priceFreezes, never()).save(any());
    }

    // Pressing the button again must not give more time.
    @Test
    void freezingTwiceKeepsTheFirstFreeze() throws Exception {
        PriceFreeze first = new PriceFreeze();
        first.setId("x");
        first.setType(BookingType.FLIGHT);
        first.setTargetId("f1");
        first.setOption("ECONOMY");
        first.setTitle("NLG101, DEL to BOM");
        first.setQuote(new PriceQuote(new BigDecimal("5000.00"), 1, List.of()));
        first.setExpiresAt(Instant.now().plusSeconds(600));
        when(priceFreezes.findById(anyString())).thenReturn(Optional.of(first));
        freeze("{\"type\":\"FLIGHT\",\"targetId\":\"f1\",\"option\":\"ECONOMY\"}", "u1")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.price").value(5000));
        verify(priceFreezes, never()).save(any());

        when(priceFreezes.findByUserIdAndExpiresAtAfterOrderByExpiresAt(any(), any())).thenReturn(List.of(first));
        mockMvc.perform(get("/price-freezes").header("Authorization", token("u1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].price").value(5000)).andExpect(jsonPath("$[0].title").exists());
        mockMvc.perform(delete("/price-freezes/x").header("Authorization", token("u1"))).andExpect(status().isNoContent());
        verify(priceFreezes).deleteByIdAndUserId("x", "u1");
    }

    private Flight flight(String id, String price, int seats, int left) {
        Flight f = new Flight();
        f.setId(id);
        f.setFlightNumber("NLG101");
        f.setAirline("Nilgagan Air");
        f.setFromCode("DEL");
        f.setToCode("BOM");
        f.setDepartureTime(Instant.parse(HOLIDAY + "T06:00:00Z"));
        f.setArrivalTime(f.getDepartureTime().plusSeconds(7200));
        f.setBasePrice(new BigDecimal(price));
        f.setCabins(List.of(new Cabin(CabinType.ECONOMY, new BigDecimal(price), seats, left)));
        return f;
    }

    private String flightBody(int seats) {
        return "{\"flightId\":\"f1\",\"cabinType\":\"ECONOMY\",\"seatCount\":%d,\"travellers\":[%s]}".formatted(seats,
                String.join(",", java.util.Collections.nCopies(seats, "{\"firstName\":\"Asha\",\"age\":26}")));
    }

    private ResultActions bookFlight(int seats) throws Exception {
        return mockMvc.perform(post("/bookings/flights").header("Authorization", token("u1"))
                .contentType(MediaType.APPLICATION_JSON).content(flightBody(seats)));
    }

    // The stay is less than 30 nights but can be far away, so the date rules allow it.
    private ResultActions bookHotel() throws Exception {
        return mockMvc.perform(post("/bookings/hotels").header("Authorization", token("u1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(("{\"hotelId\":\"h1\",\"roomTypeName\":\"Deluxe\",\"roomCount\":1,\"checkIn\":\"%s\",\"checkOut\":\"%s\","
                        + "\"travellers\":[{\"firstName\":\"Asha\",\"age\":26}]}")
                        .formatted(HOLIDAY.minusDays(1), HOLIDAY.plusDays(1))));
    }

    private ResultActions freeze(String body, String user) throws Exception {
        return mockMvc.perform(post("/price-freezes").header("Authorization", token(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String token(String user) {
        return "Bearer " + jwtService.generateToken(new Users(user, "Asha", "Patel", "a@example.com", "x", "USER", null));
    }
}
