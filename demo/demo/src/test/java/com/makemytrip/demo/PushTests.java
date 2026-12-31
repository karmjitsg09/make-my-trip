package com.makemytrip.demo;

import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.FlightUpdate;
import com.makemytrip.demo.models.PushKeys;
import com.makemytrip.demo.models.PushSubscription;
import com.makemytrip.demo.models.TrackedFlight;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.PushKeysRepositary;
import com.makemytrip.demo.repositaries.PushSubscriptionRepositary;
import com.makemytrip.demo.repositaries.TrackedFlightRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.services.JwtService;
import com.makemytrip.demo.services.PushSender;
import com.makemytrip.demo.services.PushServices;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
class PushTests {

    private static final String ADDRESS = "https://fcm.googleapis.com/fcm/send/abc";
    private static final String KEY = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String SECRET = "BTBZMqHH6r4Tts7J_aSIgg";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private PushServices pushServices;
    @MockitoBean
    private MongoClient mongoClient;
    @MockitoBean
    private UserRepositary userRepositary;
    @MockitoBean
    private FlightRepositary flightRepositary;
    @MockitoBean
    private TrackedFlightRepositary trackedFlights;
    @MockitoBean
    private PushSubscriptionRepositary subscriptions;
    @MockitoBean
    private PushKeysRepositary pushKeys;
    @MockitoBean
    private PushSender sender;

    private TrackedFlight tracked;
    private Instant newsAt;

    @BeforeEach
    void setUp() {
        when(pushKeys.insert(any(PushKeys.class))).thenAnswer(i -> i.getArgument(0));
        newsAt = Instant.parse("2027-01-08T04:00:00Z");
        Flight flight = new Flight();
        flight.setId("f1");
        flight.setFlightNumber("NLG101");
        flight.setFromCode("DEL");
        flight.setToCode("GOI");
        flight.setDepartureTime(Instant.parse("2027-01-08T06:30:00Z"));
        flight.setArrivalTime(Instant.parse("2027-01-08T09:00:00Z"));
        flight.setUpdates(List.of(new FlightUpdate(newsAt, FlightStatus.DELAYED, 60, "Fog in Delhi")));
        when(flightRepositary.findAllById(any())).thenReturn(List.of(flight));

        tracked = new TrackedFlight();
        tracked.setUserId("u1");
        tracked.setFlightId("f1");
        tracked.setSeenAt(newsAt.minusSeconds(600));
        when(trackedFlights.findByUserIdOrderByStartedAtDesc("u1")).thenReturn(List.of(tracked));
        when(trackedFlights.claimPush(anyString(), any())).thenReturn(1L);
        when(subscriptions.findAll()).thenReturn(List.of(subscription(ADDRESS)));
        when(sender.send(any(), anyString(), any())).thenReturn(true);
    }

    @Test
    void theBrowserGetsOnlyThePublicKey() throws Exception {
        mockMvc.perform(get("/push/key")).andExpect(status().isUnauthorized());
        PushKeys keys = new PushKeys("web-push", "the-public-key", "the-private-key");
        when(pushKeys.findById("web-push")).thenReturn(Optional.of(keys));
        send(get("/push/key"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.publicKey").isNotEmpty())
                .andExpect(content().string(not(containsString("rivate"))));
    }

    @Test
    void aBrowserCanBeAddedAndRemoved() throws Exception {
        mockMvc.perform(post("/push/subscriptions").contentType(MediaType.APPLICATION_JSON).content(body(ADDRESS, KEY, SECRET)))
                .andExpect(status().isUnauthorized());
        send(post("/push/subscriptions"), body(ADDRESS, KEY, SECRET)).andExpect(status().isNoContent());
        ArgumentCaptor<PushSubscription> saved = ArgumentCaptor.forClass(PushSubscription.class);
        verify(subscriptions).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo("u1");
        assertThat(saved.getValue().getEndpoint()).isEqualTo(ADDRESS);

        send(delete("/push/subscriptions"), "{\"endpoint\":\"" + ADDRESS + "\"}").andExpect(status().isNoContent());
        verify(subscriptions).deleteByEndpointAndUserId(ADDRESS, "u1");
    }

    @Test
    void strangeAddressesAndKeysAreRefused() throws Exception {
        send(post("/push/subscriptions"), body("https://evil.example/x", KEY, SECRET)).andExpect(status().isBadRequest());
        send(post("/push/subscriptions"), body("http://localhost:8080/admin", KEY, SECRET)).andExpect(status().isBadRequest());
        send(post("/push/subscriptions"), body(ADDRESS, "short", SECRET)).andExpect(status().isBadRequest());
        send(post("/push/subscriptions"), body(ADDRESS, KEY, "")).andExpect(status().isBadRequest());
        send(post("/push/subscriptions"), "{\"endpoint\":\"" + ADDRESS + "\"}").andExpect(status().isBadRequest());
        verify(subscriptions, never()).save(any());
    }

    @Test
    void theOldestBrowserMakesRoomForANewOne() throws Exception {
        List<PushSubscription> five = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            five.add(subscription(ADDRESS + i));
        }
        when(subscriptions.findByUserIdOrderByCreatedAtAsc("u1")).thenReturn(five);
        send(post("/push/subscriptions"), body(ADDRESS + "3", KEY, SECRET)).andExpect(status().isNoContent());
        verify(subscriptions, never()).delete(any());
        send(post("/push/subscriptions"), body(ADDRESS, KEY, SECRET)).andExpect(status().isNoContent());
        verify(subscriptions).delete(five.get(0));
    }

    @Test
    void newsIsSentToTheBrowser() {
        pushServices.sendNews(newsAt.plusSeconds(20));
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(sender).send(any(), message.capture(), any());
        assertThat(message.getValue()).contains("\"title\":\"NLG101: Delayed by 1h\"")
                .contains("\"body\":\"Fog in Delhi. DEL to GOI, leaves at 13:00, arrives at 15:30\"")
                .contains("\"tag\":\"f1-2027-01-08T04:00:00Z\"").contains("\"url\":\"/status\"");
        verify(trackedFlights).claimPush("u1|f1", newsAt);
    }

    // Two copies of the backend may run at the same time. Only the one that claims the news sends it.
    @Test
    void newsIsSentOnlyOnce() {
        when(trackedFlights.claimPush(anyString(), any())).thenReturn(1L, 0L);
        pushServices.sendNews(newsAt.plusSeconds(20));
        pushServices.sendNews(newsAt.plusSeconds(30));
        verify(sender, times(1)).send(any(), anyString(), any());
    }

    @Test
    void seenAndOldNewsIsNotSent() {
        pushServices.sendNews(newsAt.plus(Duration.ofMinutes(150)));
        tracked.setSeenAt(newsAt.plusSeconds(5));
        pushServices.sendNews(newsAt.plusSeconds(20));
        verify(sender, never()).send(any(), anyString(), any());
        verify(trackedFlights, never()).claimPush(anyString(), any());
    }

    @Test
    void aBrowserThatIsGoneIsForgottenAndTheOthersStillGetTheNews() {
        PushSubscription gone = subscription(ADDRESS + "-gone");
        when(subscriptions.findAll()).thenReturn(List.of(gone, subscription(ADDRESS)));
        when(sender.send(eq(gone), anyString(), any())).thenReturn(false);
        pushServices.sendNews(newsAt.plusSeconds(20));
        verify(subscriptions).delete(gone);
        verify(sender, times(2)).send(any(), anyString(), any());
    }

    private PushSubscription subscription(String address) {
        return new PushSubscription(address, "u1", KEY, SECRET, Instant.now());
    }

    private String body(String address, String key, String secret) {
        return "{\"endpoint\":\"" + address + "\",\"expirationTime\":null,\"keys\":{\"p256dh\":\"" + key
                + "\",\"auth\":\"" + secret + "\"}}";
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        request.header("Authorization", "Bearer "
                + jwtService.generateToken(new Users("u1", "Asha", "Patel", "a@example.com", "x", "USER", null)));
        return mockMvc.perform(body == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
