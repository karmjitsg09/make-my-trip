package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.FlightStatusResponse;
import com.makemytrip.demo.dto.PushSubscriptionRequest;
import com.makemytrip.demo.dto.TrackedFlightResponse;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.PushKeys;
import com.makemytrip.demo.models.PushSubscription;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import com.makemytrip.demo.repositaries.PushKeysRepositary;
import com.makemytrip.demo.repositaries.PushSubscriptionRepositary;
import com.makemytrip.demo.repositaries.TrackedFlightRepositary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Notifications about tracked flights that also arrive when the website is closed
@Service
public class PushServices {

    private static final Logger log = LoggerFactory.getLogger(PushServices.class);
    private static final String KEYS_ID = "web-push";
    private static final int MOST_BROWSERS = 5;

    // After the backend has slept, older news is not sent any more. It is still on the website.
    private static final Duration STILL_NEWS = Duration.ofHours(2);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(FlightSearchRepositary.INDIA);

    private final PushSubscriptionRepositary subscriptions;
    private final PushKeysRepositary pushKeys;
    private final TrackedFlightRepositary trackedFlights;
    private final FlightStatusServices flightStatusServices;
    private final PushSender sender;
    private final ObjectMapper objectMapper;

    private PushKeys keys;

    public PushServices(
            PushSubscriptionRepositary subscriptions,
            PushKeysRepositary pushKeys,
            TrackedFlightRepositary trackedFlights,
            FlightStatusServices flightStatusServices,
            PushSender sender,
            ObjectMapper objectMapper
    ) {
        this.subscriptions = subscriptions;
        this.pushKeys = pushKeys;
        this.trackedFlights = trackedFlights;
        this.flightStatusServices = flightStatusServices;
        this.sender = sender;
        this.objectMapper = objectMapper;
    }

    public String publicKey() {
        return keys().getPublicKey();
    }

    // Saving the same browser again only updates it, also when another person has logged in on it.
    public void subscribe(String userId, PushSubscriptionRequest request) {
        List<PushSubscription> mine = subscriptions.findByUserIdOrderByCreatedAtAsc(userId);
        boolean known = mine.stream().anyMatch(s -> s.getEndpoint().equals(request.endpoint()));
        if (!known && mine.size() >= MOST_BROWSERS) {
            subscriptions.delete(mine.get(0));
        }
        subscriptions.save(new PushSubscription(request.endpoint(), userId, request.keys().p256dh(),
                request.keys().auth(), Instant.now()));
    }

    public void unsubscribe(String userId, String endpoint) {
        subscriptions.deleteByEndpointAndUserId(endpoint, userId);
    }

    // PushJob calls this every few seconds.
    public void sendNews(Instant now) {
        Map<String, List<PushSubscription>> browsersOf = subscriptions.findAll().stream()
                .collect(Collectors.groupingBy(PushSubscription::getUserId));
        browsersOf.forEach((userId, browsers) -> {
            try {
                for (TrackedFlightResponse tracked : flightStatusServices.tracked(userId, now)) {
                    sendNews(userId, tracked, browsers, now);
                }
            } catch (RuntimeException ex) {
                // A problem with one person must not stop the news for the others.
                log.warn("Could not send flight news: {}", ex.toString());
            }
        });
    }

    // Only the newest piece of news of each flight, so nobody gets five messages at once
    private void sendNews(String userId, TrackedFlightResponse tracked, List<PushSubscription> browsers, Instant now) {
        FlightStatusResponse flight = tracked.flight();
        FlightStatusResponse.Update news = flight.updates().stream()
                .filter(FlightStatusResponse.Update::important).findFirst().orElse(null);
        if (tracked.unseen() == 0 || news == null || news.at().isBefore(now.minus(STILL_NEWS))) {
            return;
        }
        if (trackedFlights.claimPush(FlightStatusServices.id(userId, flight.flightId()), news.at()) == 0) {
            return; // already sent
        }
        String message = objectMapper.writeValueAsString(Map.of(
                "title", flight.flightNumber() + ": " + news.title(),
                "body", (news.reason() == null ? "" : news.reason() + ". ")
                        + flight.fromCode() + " to " + flight.toCode() + ", " + times(news),
                // The same tag as in lib/tracking.ts, so an open website and this message never show the news twice.
                "tag", flight.flightId() + "-" + news.at(),
                "url", "/status"));
        for (PushSubscription browser : browsers) {
            if (!sender.send(browser, message, keys())) {
                subscriptions.delete(browser);
            }
        }
    }

    private String times(FlightStatusResponse.Update news) {
        String arrival = CLOCK.format(news.expectedArrival());
        if (news.status() == FlightStatus.CANCELLED) {
            return "this flight will not leave";
        }
        if (news.status() == FlightStatus.LANDED) {
            return "landed at " + arrival;
        }
        return news.status() == FlightStatus.DEPARTED ? "arrives at " + arrival
                : "leaves at " + CLOCK.format(news.expectedDeparture()) + ", arrives at " + arrival;
    }

    // Kept in the database, because a new key pair would cut off every browser that already said yes.
    private synchronized PushKeys keys() {
        if (keys == null) {
            keys = pushKeys.findById(KEYS_ID).orElseGet(() -> {
                WebPush.Keys made = WebPush.newKeys();
                try {
                    return pushKeys.insert(new PushKeys(KEYS_ID, made.publicKey(), made.privateKey()));
                } catch (DuplicateKeyException ex) {
                    return pushKeys.findById(KEYS_ID).orElseThrow(); // another copy of the backend was faster
                }
            });
        }
        return keys;
    }
}
