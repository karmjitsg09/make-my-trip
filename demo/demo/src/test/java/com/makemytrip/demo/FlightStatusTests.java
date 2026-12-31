package com.makemytrip.demo;

import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.FlightUpdate;
import com.makemytrip.demo.models.TrackedFlight;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.FlightInventoryRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import com.makemytrip.demo.repositaries.TrackedFlightRepositary;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FlightStatusTests {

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
    private TrackedFlightRepositary trackedFlights;

    private Flight flight;

    @BeforeEach
    void setUp() {
        // Delayed by an admin ten minutes ago, so the made-up feed does not matter here.
        flight = new Flight();
        flight.setId("f1");
        flight.setFlightNumber("NLG101");
        flight.setAirline("Nilgagan Air");
        flight.setFromCode("DEL");
        flight.setToCode("BOM");
        flight.setDepartureTime(Instant.now().plus(Duration.ofDays(3)));
        flight.setArrivalTime(flight.getDepartureTime().plus(Duration.ofHours(2)));
        flight.setUpdates(List.of(new FlightUpdate(Instant.now().minusSeconds(600), FlightStatus.DELAYED, 60, "Fog in Delhi")));
        when(flightRepositary.findById("f1")).thenReturn(Optional.of(flight));
        when(flightRepositary.findAllById(any())).thenReturn(List.of(flight));
        when(trackedFlights.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void anyoneCanCheckAFlight() throws Exception {
        mockMvc.perform(get("/flights/f1/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELAYED"))
                .andExpect(jsonPath("$.title").value("Delayed by 1h"))
                .andExpect(jsonPath("$.reason").value("Fog in Delhi"))
                .andExpect(jsonPath("$.delayMinutes").value(60))
                .andExpect(jsonPath("$.expectedDeparture").value(flight.getDepartureTime().plusSeconds(3600).toString()))
                .andExpect(jsonPath("$.updates[0].title").value("Delayed by 1h"));
        mockMvc.perform(get("/flights/f1")).andExpect(jsonPath("$.liveStatus").value("DELAYED"))
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.delayMinutes").value(60));
        mockMvc.perform(get("/flights/none/status")).andExpect(status().isNotFound());
    }

    @Test
    void theBoardShowsFlightsOfTheNextDay() throws Exception {
        when(flightSearch.findBetween(any(), any(), eq("NLG1"))).thenReturn(List.of(flight));
        mockMvc.perform(get("/flights/live?number= nlg1 ")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].flightNumber").value("NLG101"));
        mockMvc.perform(get("/flights/live?number=NLG-1.*")).andExpect(status().isBadRequest());
    }

    @Test
    void flightsWithNewsComeFirstAndLandedFlightsLast() throws Exception {
        when(flightSearch.findBetween(any(), any(), eq(""))).thenReturn(List.of(
                flightNow("LANDED1", FlightStatus.LANDED, -5), flightNow("ONTIME1", FlightStatus.SCHEDULED, 2),
                flightNow("FLYING1", FlightStatus.DEPARTED, -1), flightNow("DELAYED2", FlightStatus.DELAYED, 9),
                flightNow("DELAYED1", FlightStatus.DELAYED, 8), flightNow("BOARDING1", FlightStatus.BOARDING, 1)));
        mockMvc.perform(get("/flights/live")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].flightNumber").value(contains(
                        "BOARDING1", "DELAYED1", "DELAYED2", "FLYING1", "ONTIME1", "LANDED1")));
    }

    private Flight flightNow(String number, FlightStatus status, int hoursFromNow) {
        Flight f = new Flight();
        f.setId(number);
        f.setFlightNumber(number);
        f.setDepartureTime(Instant.now().plus(Duration.ofHours(hoursFromNow)));
        f.setArrivalTime(f.getDepartureTime().plus(Duration.ofHours(3)));
        f.setUpdates(List.of(new FlightUpdate(Instant.now().minusSeconds(5), status, 0, null)));
        return f;
    }

    @Test
    void trackingNeedsALoginAndSavesOnlyOnce() throws Exception {
        mockMvc.perform(get("/tracking")).andExpect(status().isUnauthorized());
        send(post("/tracking"), "{\"flightId\":\"f1\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.flight.flightNumber").value("NLG101"));
        ArgumentCaptor<TrackedFlight> saved = ArgumentCaptor.forClass(TrackedFlight.class);
        verify(trackedFlights).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo("u1");
        assertThat(saved.getValue().getExpiresAt()).isAfter(flight.getArrivalTime());

        when(trackedFlights.findById(anyString())).thenReturn(Optional.of(saved.getValue()));
        send(post("/tracking"), "{\"flightId\":\"f1\"}").andExpect(status().isCreated());
        verify(trackedFlights).save(any());
        send(post("/tracking"), "{\"flightId\":\"none\"}").andExpect(status().isNotFound());
        send(post("/tracking"), "{}").andExpect(status().isBadRequest());
    }

    @Test
    void theListCountsImportantNewsNotSeenYet() throws Exception {
        TrackedFlight tracked = new TrackedFlight();
        tracked.setUserId("u1");
        tracked.setFlightId("f1");
        tracked.setSeenAt(Instant.now().minusSeconds(3600));
        when(trackedFlights.findByUserIdOrderByStartedAtDesc("u1")).thenReturn(List.of(tracked));
        send(get("/tracking"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unseen").value(1))
                .andExpect(content().string(not(containsString("u1"))));
        tracked.setSeenAt(Instant.now());
        send(get("/tracking"), null).andExpect(jsonPath("$[0].unseen").value(0));
        send(post("/tracking/seen"), null).andExpect(status().isNoContent());
        verify(trackedFlights).markSeen(eq("u1"), any());
        send(delete("/tracking/f1"), null).andExpect(status().isNoContent());
        verify(trackedFlights).deleteByUserIdAndFlightId("u1", "f1");
    }

    @Test
    void tenFlightsAreTheMost() throws Exception {
        when(trackedFlights.countByUserId("u1")).thenReturn(10L);
        send(post("/tracking"), "{\"flightId\":\"f1\"}").andExpect(status().isConflict());
        verify(trackedFlights, never()).save(any());
    }

    // The demo flight goes through a whole journey in about two minutes.
    @Test
    void theDemoFlightRunsOnAFastClock() throws Exception {
        TrackedFlight demo = new TrackedFlight();
        demo.setUserId("u1");
        demo.setFlightId("DEMO");
        when(trackedFlights.findByUserIdOrderByStartedAtDesc("u1")).thenReturn(List.of(demo));
        demo.setStartedAt(Instant.now().minusSeconds(5));
        demo.setSeenAt(demo.getStartedAt());
        send(get("/tracking"), null).andExpect(jsonPath("$[0].flight.demo").value(true))
                .andExpect(jsonPath("$[0].flight.status").value("DELAYED"))
                .andExpect(jsonPath("$[0].flight.reason").isNotEmpty());
        demo.setStartedAt(Instant.now().minusSeconds(180));
        send(get("/tracking"), null).andExpect(jsonPath("$[0].flight.status").value("LANDED"));
        send(post("/tracking/demo"), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.flight.flightId").value("DEMO"));
    }

    @Test
    void onlyAdminsPostUpdates() throws Exception {
        String body = "{\"status\":\"DELAYED\",\"delayMinutes\":90,\"reason\":\" Late aircraft \"}";
        send(post("/admin/flights/f1/status"), body).andExpect(status().isForbidden());
        when(flightInventory.addUpdate(eq("f1"), any())).thenReturn(Optional.of(flight));
        admin(body).andExpect(status().isOk());
        ArgumentCaptor<FlightUpdate> saved = ArgumentCaptor.forClass(FlightUpdate.class);
        verify(flightInventory).addUpdate(eq("f1"), saved.capture());
        assertThat(saved.getValue().getReason()).isEqualTo("Late aircraft");
        assertThat(saved.getValue().getDelayMinutes()).isEqualTo(90);

        admin("{\"status\":\"DELAYED\",\"reason\":\"x\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Say how many minutes the flight is delayed"));
        admin("{\"status\":\"CANCELLED\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Give travellers a reason"));
        admin("{}").andExpect(status().isBadRequest());
    }

    private ResultActions admin(String body) throws Exception {
        return mockMvc.perform(post("/admin/flights/f1/status").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        request.header("Authorization", token("USER"));
        return mockMvc.perform(body == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String token(String role) {
        return "Bearer " + jwtService.generateToken(new Users("u1", "Asha", "Patel", "a@example.com", "x", role, null));
    }
}
