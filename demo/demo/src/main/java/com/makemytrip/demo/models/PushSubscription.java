package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

// One browser that wants notifications, also when the website is closed
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "PushSubscriptions")
public class PushSubscription {
    // The address of this browser at Google, Mozilla, Microsoft or Apple. They pass our message on.
    @Id
    private String endpoint;
    private String userId;

    // Made by the browser. We lock each message with these, so only that browser can read it.
    private String p256dh;
    private String auth;
    private Instant createdAt;
}
