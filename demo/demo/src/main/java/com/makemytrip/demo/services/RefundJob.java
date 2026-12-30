package com.makemytrip.demo.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

// Moves refunds to their next step in the background.
@Component
public class RefundJob {

    private final CancellationServices cancellationServices;

    public RefundJob(CancellationServices cancellationServices) {
        this.cancellationServices = cancellationServices;
    }

    @Scheduled(fixedDelayString = "${app.refund.check-ms:30000}")
    public void moveRefunds() {
        cancellationServices.moveRefunds(Instant.now());
    }
}
