package com.makemytrip.demo;

import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.SavedItem;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.HotelRepositary;
import com.makemytrip.demo.repositaries.SavedItemRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.services.JwtService;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SavedTests {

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
    private HotelRepositary hotelRepositary;
    @MockitoBean
    private SavedItemRepositary savedItems;

    private Flight flight;
    private Hotel hotel;

    @BeforeEach
    void setUp() {
        flight = new Flight();
        flight.setId("f1");
        flight.setFlightNumber("NLG101");
        flight.setFromCode("DEL");
        flight.setToCode("GOI");
        flight.setToCity("Goa");
        flight.setStatus(FlightStatus.SCHEDULED);
        flight.setDepartureTime(Instant.now().plusSeconds(20 * 86400));
        flight.setArrivalTime(flight.getDepartureTime().plusSeconds(7200));
        flight.setCabins(List.of(new Cabin(CabinType.ECONOMY, new BigDecimal("5000.00"), 100, 100)));
        hotel = new Hotel();
        hotel.setId("h1");
        hotel.setName("Sea View");
        hotel.setCity("Goa");
        hotel.setLowestPrice(new BigDecimal("3000.00"));
        when(flightRepositary.findById("f1")).thenReturn(Optional.of(flight));
        when(hotelRepositary.findById("h1")).thenReturn(Optional.of(hotel));
        when(flightRepositary.findAllById(any())).thenReturn(List.of(flight));
        when(hotelRepositary.findAllById(any())).thenReturn(List.of(hotel));
        when(savedItems.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void savingRemembersThePriceOfThatMoment() throws Exception {
        call(HttpMethod.PUT, "/saved/HOTEL/h1").andExpect(status().isNoContent());
        SavedItem item = lastSaved();
        assertThat(item.getId()).isEqualTo("u1|HOTEL|h1");
        assertThat(item.getPrice()).isEqualByComparingTo("3000");
        assertThat(item.getCity()).isEqualTo("Goa");
    }

    @Test
    void theListShowsHowThePriceChanged() throws Exception {
        call(HttpMethod.PUT, "/saved/FLIGHT/f1").andExpect(status().isNoContent());
        SavedItem saved = lastSaved();
        when(savedItems.findByUserIdOrderBySavedAtDesc("u1")).thenReturn(List.of(saved));
        flight.setCabins(List.of(new Cabin(CabinType.ECONOMY, new BigDecimal("4200.00"), 100, 100)));

        call(HttpMethod.GET, "/saved").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("NLG101, DEL to GOI"))
                .andExpect(jsonPath("$[0].savedPrice").value(5000))
                .andExpect(jsonPath("$[0].priceNow").value(4200))
                .andExpect(jsonPath("$[0].cabin").value("ECONOMY"))
                .andExpect(jsonPath("$[0].departureTime").exists());
    }

    // Otherwise pressing the heart again would hide a price drop.
    @Test
    void savingTwiceKeepsTheFirstPrice() throws Exception {
        when(savedItems.existsById("u1|HOTEL|h1")).thenReturn(true);
        call(HttpMethod.PUT, "/saved/HOTEL/h1").andExpect(status().isNoContent());
        verify(savedItems, never()).save(any());
    }

    @Test
    void hiddenAndSoldOutPlacesHaveNoPrice() throws Exception {
        when(savedItems.findByUserIdOrderBySavedAtDesc("u1")).thenReturn(List.of(item(BookingType.HOTEL, "h1"), item(BookingType.FLIGHT, "f1")));
        hotel.setActive(false);
        flight.setCabins(List.of(new Cabin(CabinType.ECONOMY, new BigDecimal("5000.00"), 100, 0)));
        call(HttpMethod.GET, "/saved").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].priceNow").isEmpty())
                .andExpect(jsonPath("$[1].priceNow").isEmpty());
    }

    @Test
    void flightsThatHaveLeftAreNotListed() throws Exception {
        SavedItem old = item(BookingType.FLIGHT, "f1");
        old.setExpiresAt(Instant.now().minusSeconds(60));
        when(savedItems.findByUserIdOrderBySavedAtDesc("u1")).thenReturn(List.of(old));
        call(HttpMethod.GET, "/saved").andExpect(jsonPath("$").isEmpty());
        flight.setDepartureTime(Instant.now().minusSeconds(60));
        call(HttpMethod.PUT, "/saved/FLIGHT/f1").andExpect(status().isConflict());
    }

    @Test
    void savingHasLimitsAndNeedsALogin() throws Exception {
        mockMvc.perform(get("/saved")).andExpect(status().isUnauthorized());
        call(HttpMethod.PUT, "/saved/HOTEL/none").andExpect(status().isNotFound());
        call(HttpMethod.PUT, "/saved/CAR/h1").andExpect(status().isBadRequest());
        when(savedItems.countByUserId("u1")).thenReturn(30L);
        call(HttpMethod.PUT, "/saved/HOTEL/h1").andExpect(status().isConflict());
        verify(savedItems, never()).save(any());
    }

    @Test
    void removingOnlyTouchesTheOwnList() throws Exception {
        call(HttpMethod.DELETE, "/saved/HOTEL/h1").andExpect(status().isNoContent());
        verify(savedItems).deleteById("u1|HOTEL|h1");
    }

    private SavedItem item(BookingType type, String target) {
        SavedItem item = new SavedItem();
        item.setType(type);
        item.setTargetId(target);
        item.setTitle("Something");
        item.setPrice(new BigDecimal("3000.00"));
        return item;
    }

    private SavedItem lastSaved() {
        ArgumentCaptor<SavedItem> saved = ArgumentCaptor.forClass(SavedItem.class);
        verify(savedItems).save(saved.capture());
        return saved.getValue();
    }

    private ResultActions call(HttpMethod method, String path) throws Exception {
        return mockMvc.perform(request(method, path).header("Authorization",
                "Bearer " + jwtService.generateToken(new Users("u1", "Asha", "Patel", "a@example.com", "x", "USER", null))));
    }
}
