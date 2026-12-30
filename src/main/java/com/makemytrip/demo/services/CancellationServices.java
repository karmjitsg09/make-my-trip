package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.BookingResponse;
import com.makemytrip.demo.dto.CancelReasonCount;
import com.makemytrip.demo.dto.CancelRequest;
import com.makemytrip.demo.dto.CancellationPreview;
import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.PaymentMode;
import com.makemytrip.demo.models.Refund;
import com.makemytrip.demo.models.RefundRule;
import com.makemytrip.demo.models.RefundStatus;
import com.makemytrip.demo.repositaries.BookingAtomicRepositary;
import com.makemytrip.demo.repositaries.BookingRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class CancellationServices {

    private static final Logger log = LoggerFactory.getLogger(CancellationServices.class);
    private static final int BANK_WORKING_DAYS = 7;
    private static final Duration RETRY_AFTER = Duration.ofMinutes(15);
    private static final int BATCH_SIZE = 50;

    private final BookingRepositary bookingRepositary;
    private final BookingAtomicRepositary bookingAtomic;
    private final FlightRepositary flightRepositary;
    private final BookingServices bookingServices;
    private final PaymentService paymentService;
    private final Duration demoStep;

    public CancellationServices(
            BookingRepositary bookingRepositary,
            BookingAtomicRepositary bookingAtomic,
            FlightRepositary flightRepositary,
            BookingServices bookingServices,
            PaymentService paymentService,
            @Value("${app.refund.demo-step-minutes:2}") long demoStepMinutes
    ) {
        this.bookingRepositary = bookingRepositary;
        this.bookingAtomic = bookingAtomic;
        this.flightRepositary = flightRepositary;
        this.bookingServices = bookingServices;
        this.paymentService = paymentService;
        this.demoStep = Duration.ofMinutes(demoStepMinutes);
    }

    public CancellationPreview preview(String userId, String bookingId) {
        Booking booking = findOwned(userId, bookingId);
        Instant now = Instant.now();
        Refund refund = calculate(booking, now);
        BigDecimal paid = booking.getStatus() == BookingStatus.PENDING ? BigDecimal.ZERO : booking.getTotalAmount();
        return new CancellationPreview(paid, refund.getAmount(), refund.getPercent(), refund.getRule(),
                refund.getExpectedBy(), CancellationPreview.allRules());
    }

    public BookingResponse cancel(String userId, String bookingId, CancelRequest request) {
        Booking booking = findOwned(userId, bookingId);
        // Cancelling again just shows the first cancellation. Nothing is refunded twice.
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return BookingResponse.from(booking);
        }
        Instant now = Instant.now();
        Refund refund = calculate(booking, now);
        if (refund.getAmount().compareTo(request.refundAmount()) != 0) {
            throw conflict("The refund amount has changed. Please check it and try again.");
        }
        return bookingAtomic.cancelAtomically(
                        bookingId, userId, booking.getStatus(), request.reason(), refund, now)
                .map(cancelled -> {
                    // Only the request that changed the booking gets here, so seats go back once.
                    bookingServices.releaseInventory(cancelled);
                    return BookingResponse.from(cancelled);
                })
                .orElseGet(() -> {
                    // It changed at the same moment: cancelled by another click, paid or expired.
                    Booking latest = findOwned(userId, bookingId);
                    if (latest.getStatus() == BookingStatus.CANCELLED) {
                        return BookingResponse.from(latest);
                    }
                    throw conflict("This booking has just changed. Please check it and try again.");
                });
    }

    public List<CancelReasonCount> countReasons() {
        return bookingAtomic.countCancelReasons();
    }

    // Runs in the background: PENDING -> PROCESSED -> COMPLETED.
    public void moveRefunds(Instant now) {
        for (Booking booking : bookingAtomic.findDueRefunds(now, BATCH_SIZE)) {
            try {
                if (booking.getRefund().getStatus() == RefundStatus.PROCESSED) {
                    bookingAtomic.completeRefund(booking.getId(), now);
                } else {
                    sendRefund(booking, now);
                }
            } catch (RuntimeException ex) {
                // It stays PENDING and is tried again later.
                log.warn("Could not move the refund of booking {}: {}", booking.getReference(), ex.getMessage());
            }
        }
    }

    private void sendRefund(Booking booking, Instant now) {
        // Claiming it first means two servers never send the same refund together.
        if (!bookingAtomic.claimRefund(booking.getId(), booking.getRefund().getNextStepAt(), now.plus(RETRY_AFTER))) {
            return;
        }
        String refundId = paymentService.sendRefund(booking);
        Instant expectedBy = isDemo(booking) ? now.plus(demoStep) : RefundRules.addWorkingDays(now, BANK_WORKING_DAYS);
        bookingAtomic.markRefundProcessed(booking.getId(), refundId, now, expectedBy);
    }

    private Refund calculate(Booking booking, Instant now) {
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw conflict("This booking is already cancelled");
        }
        if (booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw conflict("This booking cannot be cancelled");
        }
        Flight flight = booking.getType() == BookingType.FLIGHT
                ? flightRepositary.findById(booking.getFlightId()).orElse(null)
                : null;
        if (RefundRules.hasStarted(booking, flight, now)) {
            throw conflict("This trip has already started, so it cannot be cancelled");
        }
        RefundRule rule = RefundRules.choose(booking, flight, now);
        Refund refund = new Refund();
        refund.setRule(rule);
        refund.setPercent(rule.getPercent());
        refund.setAmount(RefundRules.amount(booking.getTotalAmount(), rule));
        if (refund.getAmount().signum() == 0) {
            refund.setStatus(RefundStatus.NONE);
            return refund;
        }
        refund.setStatus(RefundStatus.PENDING);
        // A demo refund moves no money, so it goes through the steps in minutes instead of days.
        refund.setNextStepAt(isDemo(booking) ? now.plus(demoStep) : now);
        refund.setExpectedBy(isDemo(booking)
                ? now.plus(demoStep.multipliedBy(2))
                : RefundRules.addWorkingDays(now, BANK_WORKING_DAYS));
        return refund;
    }

    private boolean isDemo(Booking booking) {
        return booking.getPaymentMode() == PaymentMode.DEMO;
    }

    private Booking findOwned(String userId, String bookingId) {
        return bookingRepositary.findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
