package com.makemytrip.demo.services;

import com.makemytrip.demo.models.PushKeys;
import com.makemytrip.demo.models.PushSubscription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

// Sends one message to one browser, through the notification service of that browser.
@Component
public class PushSender {

    private static final Logger log = LoggerFactory.getLogger(PushSender.class);

    // Java's HttpClient does not follow redirects by itself, so a request only goes to the address we checked.
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String website;

    public PushSender(@Value("${app.cors.allowed-origin:http://localhost:3000}") String allowedOrigin) {
        // The services want a contact address that starts with https.
        this.website = allowedOrigin.trim().startsWith("https://") ? allowedOrigin.trim() : "https://localhost";
    }

    // False when this browser can never be reached again, so we can forget it.
    public boolean send(PushSubscription browser, String message, PushKeys keys) {
        String address = browser.getEndpoint();
        if (!WebPush.isPushService(address)) {
            return false;
        }
        try {
            byte[] locked = WebPush.lock(message.getBytes(StandardCharsets.UTF_8), browser.getP256dh(), browser.getAuth());
            String signature = WebPush.signature(address, website,
                    new WebPush.Keys(keys.getPublicKey(), keys.getPrivateKey()), Instant.now());
            HttpRequest request = HttpRequest.newBuilder(URI.create(address))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", signature)
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("TTL", "3600") // a phone that is off for longer than an hour does not get old news
                    .header("Urgency", "high")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(locked))
                    .build();
            int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status >= 300) {
                log.warn("The notification service answered {}", status);
            }
            return status != 404 && status != 410;
        } catch (IllegalArgumentException ex) {
            return false;
        } catch (IOException ex) {
            log.warn("Could not reach the notification service: {}", ex.toString());
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return true;
        }
    }
}
