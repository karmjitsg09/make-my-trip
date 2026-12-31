package com.makemytrip.demo.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

// Looks for flight news in the background and sends it to the browsers that asked for it.
@Component
public class PushJob {

    private final PushServices pushServices;

    public PushJob(PushServices pushServices) {
        this.pushServices = pushServices;
    }

    @Scheduled(fixedDelayString = "${app.push.check-ms:10000}")
    public void sendNews() {
        pushServices.sendNews(Instant.now());
    }
}
