package com.makemytrip.demo;

import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.RoomType;
import com.makemytrip.demo.models.TravelPreferences;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.BookingAtomicRepositary;
import com.makemytrip.demo.repositaries.BookingRepositary;
import com.makemytrip.demo.repositaries.FlightInventoryRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.HotelRepositary;
import com.makemytrip.demo.repositaries.PreferencesRepositary;
import com.makemytrip.demo.repositaries.PriceFreezeRepositary;
import com.makemytrip.demo.repositaries.RoomInventoryRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.services.BookingServices;
import com.makemytrip.demo.services.JwtService;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeatTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private BookingServices bookingServices;
    @MockitoBean
    private MongoClient mongoClient;
    @MockitoBean
    private UserRepositary userRepositary;
    @MockitoBean
    private FlightRepositary flightRepositary;
    @MockitoBean
    private FlightInventoryRepositary flightInventory;
    @MockitoBean
    private HotelRepositary hotelRepositary;
    @MockitoBean
    private RoomInventoryRepositary roomInventory;
    @MockitoBean
    private BookingRepositary bookingRepositary;
    @MockitoBean
    private BookingAtomicRepositary bookingAtomic;
    @MockitoBean
    private PriceFreezeRepositary priceFreezes;
    @MockitoBean
    private PreferencesRepositary preferencesRepositary;

    private Flight flight;

    @BeforeEach
    void setUp() {
        flight = new Flight();
        flight.setId("f1");
        flight.setFlightNumber("NLG101");
        flight.setFromCode("DEL");
        flight.setToCode("BOM");
        flight.setDepartureTime(Instant.now().plus(20, ChronoUnit.DAYS));
        flight.setArrivalTime(flight.getDepartureTime().plus(2, ChronoUnit.HOURS));
        flight.setBasePrice(new BigDecimal("5000.00"));
        flight.setCabins(List.of(
                new Cabin(CabinType.ECONOMY, new BigDecimal("5000.00"), 120, 119),
                new Cabin(CabinType.BUSINESS, new BigDecimal("15000.00"), 12, 12)));
        flight.setTakenSeats(List.of("ECONOMY:25C"));
        when(flightRepositary.findById("f1")).thenReturn(Optional.of(flight));
        when(flightInventory.tryReserveChosenSeats(anyString(), any(), any())).thenReturn(true);
        when(flightInventory.tryReserveSeats(anyString(), any(), anyInt())).thenReturn(true);
        when(bookingRepositary.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void anyoneCanSeeTheSeatMap() throws Exception {
        mockMvc.perform(get("/flights/f1/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cabins[0].type").value("BUSINESS"))
                .andExpect(jsonPath("$.cabins[1].type").value("ECONOMY"))
                .andExpect(jsonPath("$.cabins[1].availableSeats").value(119))
                .andExpect(jsonPath("$.cabins[1].seats.length()").value(120))
                .andExpect(jsonPath("$.cabins[1].seats[?(@.taken == true)].number").value("25C"))
                .andExpect(jsonPath("$.cabins[1].seats[0].kind").value("EXTRA_LEGROOM"))
                .andExpect(jsonPath("$.cabins[1].seats[0].fee").value(700));
        flight.setActive(false);
        mockMvc.perform(get("/flights/f1/seats")).andExpect(status().isNotFound());
    }

    @Test
    void chosenSeatsAreSavedAndTheirFeesAddedByTheServer() throws Exception {
        // 2 x 5000 + 700 (21A) + 300 (22b) = 11000, plus 12% tax = 12320
        book("[\"21A\",\" 22b \"]", 2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.seats[0]").value("21A"))
                .andExpect(jsonPath("$.seats[1]").value("22B"))
                .andExpect(jsonPath("$.priceBreakdown.baseAmount").value(10000))
                .andExpect(jsonPath("$.priceBreakdown.lines[0].label").value("Seats 21A, 22B"))
                .andExpect(jsonPath("$.priceBreakdown.lines[0].amount").value(1000))
                .andExpect(jsonPath("$.priceBreakdown.taxesAndFees").value(1320))
                .andExpect(jsonPath("$.totalAmount").value(12320));
        verify(flightInventory).tryReserveChosenSeats("f1", CabinType.ECONOMY, List.of("21A", "22B"));
        verify(flightInventory, never()).tryReserveSeats(any(), any(), anyInt());
    }

    @Test
    void wrongSeatChoicesAreRefusedBeforeAnythingIsHeld() throws Exception {
        book("[\"21A\"]", 2).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choose one seat for each traveller"));
        book("[\"21A\",\"21a\"]", 2).andExpect(status().isBadRequest());
        book("[\"99Z\",\"21B\"]", 2).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Seat 99Z is not in this cabin"));
        verify(flightInventory, never()).tryReserveChosenSeats(any(), any(), any());
    }

    @Test
    void aSeatThatWasJustTakenGivesAClearMessage() throws Exception {
        when(flightInventory.tryReserveChosenSeats(anyString(), any(), any())).thenReturn(false);
        book("[\"21A\"]", 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Someone has just taken one of these seats. Please choose again."));
        verify(bookingRepositary, never()).save(any());
    }

    @Test
    void choosingASeatIsOptional() throws Exception {
        book("null", 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.seats").isEmpty())
                .andExpect(jsonPath("$.priceBreakdown.lines").isEmpty())
                .andExpect(jsonPath("$.totalAmount").value(5600));
    }

    @Test
    void chosenSeatsAreFreedWhenSavingFailsOrTheHoldEnds() throws Exception {
        when(bookingRepositary.save(any())).thenThrow(new IllegalStateException("database down"));
        book("[\"21A\"]", 1).andExpect(status().is5xxServerError());
        verify(flightInventory).releaseChosenSeats("f1", CabinType.ECONOMY, List.of("21A"));

        Booking held = new Booking();
        held.setType(BookingType.FLIGHT);
        held.setStatus(BookingStatus.PENDING);
        held.setFlightId("f1");
        held.setCabinType(CabinType.ECONOMY);
        held.setSeatCount(1);
        held.setSeats(List.of("30F"));
        when(bookingAtomic.claimExpiredBooking(eq("b1"), any())).thenReturn(Optional.of(held));
        assertThat(bookingServices.expireOne("b1", Instant.now())).isTrue();
        verify(flightInventory).releaseChosenSeats("f1", CabinType.ECONOMY, List.of("30F"));
        verify(flightInventory, never()).releaseSeats(any(), any(), anyInt());
    }

    @Test
    void roomsShowHowManyAreFreeOnTheseDates() throws Exception {
        Hotel hotel = new Hotel();
        hotel.setId("h1");
        hotel.setName("Sea View");
        hotel.setCity("Goa");
        hotel.setRoomTypes(List.of(
                new RoomType("Standard", new BigDecimal("3000.00"), 2, 20, List.of("/s.svg")),
                new RoomType("Deluxe", new BigDecimal("4200.00"), 3, 10, null)));
        when(hotelRepositary.findById("h1")).thenReturn(Optional.of(hotel));
        LocalDate checkIn = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(10);
        when(roomInventory.findBookedRooms(List.of("h1"), List.of(checkIn.toString(), checkIn.plusDays(1).toString())))
                .thenReturn(Map.of("h1|deluxe|" + checkIn, 3, "h1|deluxe|" + checkIn.plusDays(1), 8));

        mockMvc.perform(get("/hotels/h1/rooms?checkIn=%s&checkOut=%s".formatted(checkIn, checkIn.plusDays(2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Standard"))
                .andExpect(jsonPath("$[0].freeRooms").value(20))
                .andExpect(jsonPath("$[1].freeRooms").value(2))
                .andExpect(jsonPath("$[1].pricePerNight").value(4200))
                .andExpect(jsonPath("$[1].stayPrice").value(8400));
        mockMvc.perform(get("/hotels/h1/rooms")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/hotels/none/rooms?checkIn=%s&checkOut=%s".formatted(checkIn, checkIn.plusDays(2))))
                .andExpect(status().isNotFound());
    }

    @Test
    void preferencesAreSavedForTheLoggedInUser() throws Exception {
        mockMvc.perform(get("/user/preferences")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/user/preferences").header("Authorization", token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.seatPosition").isEmpty());

        when(preferencesRepositary.save(any())).thenAnswer(i -> i.getArgument(0));
        mockMvc.perform(put("/user/preferences").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seatPosition\":\"WINDOW\",\"cabinType\":\"ECONOMY\",\"roomTypeName\":\" Deluxe \",\"userId\":\"u9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seatPosition").value("WINDOW"))
                .andExpect(jsonPath("$.roomTypeName").value("Deluxe"));
        verify(preferencesRepositary).save(new TravelPreferences("u1", "WINDOW", CabinType.ECONOMY, "Deluxe"));

        mockMvc.perform(put("/user/preferences").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"seatPosition\":\"ROOF\"}"))
                .andExpect(status().isBadRequest());
    }

    private ResultActions book(String seats, int count) throws Exception {
        String traveller = "{\"firstName\":\"Asha\",\"age\":26}";
        return mockMvc.perform(post("/bookings/flights").header("Authorization", token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"flightId\":\"f1\",\"cabinType\":\"ECONOMY\",\"seatCount\":%d,\"seats\":%s,\"travellers\":[%s]}"
                        .formatted(count, seats, String.join(",", java.util.Collections.nCopies(count, traveller)))));
    }

    private String token() {
        return "Bearer " + jwtService.generateToken(new Users("u1", "Asha", "Patel", "a@example.com", "x", "USER", null));
    }
}
