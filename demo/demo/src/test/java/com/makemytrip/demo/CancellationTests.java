package com.makemytrip.demo;

import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.CancelReason;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.PaymentMode;
import com.makemytrip.demo.models.PaymentStatus;
import com.makemytrip.demo.models.Refund;
import com.makemytrip.demo.models.RefundStatus;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.BookingAtomicRepositary;
import com.makemytrip.demo.repositaries.BookingRepositary;
import com.makemytrip.demo.repositaries.FlightInventoryRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.HotelRepositary;
import com.makemytrip.demo.repositaries.HotelSearchRepositary;
import com.makemytrip.demo.repositaries.RoomInventoryRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.services.CancellationServices;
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
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Cancelling and refunds. The booking below cost 5,600 and was paid with a demo payment.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CancellationTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private CancellationServices cancellationServices;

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
    private HotelSearchRepositary hotelSearch;
    @MockitoBean
    private RoomInventoryRepositary roomInventory;
    @MockitoBean
    private BookingRepositary bookingRepositary;
    @MockitoBean
    private BookingAtomicRepositary bookingAtomic;

    private Booking booking;
    private Flight flight;

    @BeforeEach
    void setUp() {
        Instant departure = Instant.now().plus(Duration.ofDays(30));
        flight = new Flight();
        flight.setId("f1");
        flight.setStatus(FlightStatus.SCHEDULED);
        flight.setDepartureTime(departure);
        when(flightRepositary.findById("f1")).thenAnswer(i -> Optional.of(flight));

        booking = new Booking();
        booking.setId("b1");
        booking.setReference("MMT-TEST");
        booking.setUserId("user-a");
        booking.setType(BookingType.FLIGHT);
        booking.setFlightId("f1");
        booking.setCabinType(CabinType.ECONOMY);
        booking.setSeatCount(2);
        booking.setDepartureTime(departure);
        booking.setTotalAmount(new BigDecimal("5600.00"));
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setPaymentMode(PaymentMode.DEMO);
        booking.setPaymentId("demo_pay_1");
        booking.setCreatedAt(Instant.now().minusSeconds(60));
        booking.setHoldExpiresAt(Instant.now().plusSeconds(540));

        when(bookingRepositary.findByIdAndUserId(anyString(), anyString())).thenAnswer(i ->
                "b1".equals(i.getArgument(0)) && booking.getUserId().equals(i.getArgument(1))
                        ? Optional.of(booking) : Optional.empty());
        // Copies the database rule: only a booking that is still in the expected state can be cancelled.
        when(bookingAtomic.cancelAtomically(anyString(), anyString(), any(), any(), any(), any())).thenAnswer(i -> {
            if (booking.getStatus() != i.getArgument(2)) {
                return Optional.empty();
            }
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setCancelReason(i.getArgument(3));
            booking.setRefund(i.getArgument(4));
            booking.setCancelledAt(i.getArgument(5));
            return Optional.of(booking);
        });
    }

    @Test
    void showsTheRefundAndTheRuleBeforeCancelling() throws Exception {
        mockMvc.perform(get("/bookings/b1/cancellation").header("Authorization", token("user-a", "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refundAmount").value(2800.00))
                .andExpect(jsonPath("$.paidAmount").value(5600.00))
                .andExpect(jsonPath("$.rule").value("WITHIN_24_HOURS"))
                .andExpect(jsonPath("$.percent").value(50))
                .andExpect(jsonPath("$.rules.length()").value(5));
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancellingSavesTheReasonAndStartsTheRefund() throws Exception {
        cancel("user-a", "BOOKED_BY_MISTAKE", "2800.00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("BOOKED_BY_MISTAKE"))
                .andExpect(jsonPath("$.refund.amount").value(2800.00))
                .andExpect(jsonPath("$.refund.percent").value(50))
                .andExpect(jsonPath("$.refund.status").value("PENDING"))
                .andExpect(jsonPath("$.refund.expectedBy").isNotEmpty());
        verify(flightInventory).releaseSeats("f1", CabinType.ECONOMY, 2);
    }

    @Test
    void cancellingTwiceRefundsAndReleasesOnce() throws Exception {
        cancel("user-a", "OTHER", "2800.00").andExpect(status().isOk());
        Refund first = booking.getRefund();
        cancel("user-a", "OTHER", "2800.00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refund.amount").value(2800.00));
        assertThat(booking.getRefund()).isSameAs(first);
        verify(bookingAtomic, times(1)).cancelAtomically(anyString(), anyString(), any(), any(), any(), any());
        verify(flightInventory, times(1)).releaseSeats(anyString(), any(), anyInt());
    }

    @Test
    void refundThatChangedSinceItWasShownIsRefused() throws Exception {
        booking.setCreatedAt(Instant.now().minus(Duration.ofHours(25)));
        cancel("user-a", "OTHER", "2800.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The refund amount has changed. Please check it and try again."));
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void reasonIsRequired() throws Exception {
        mockMvc.perform(post("/bookings/b1/cancel").header("Authorization", token("user-a", "USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refundAmount\":2800.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.reason").value("Choose a reason"));
        cancel("user-a", "MADE_UP_REASON", "2800.00").andExpect(status().isBadRequest());
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void anotherUsersBookingReturns404() throws Exception {
        cancel("user-b", "OTHER", "2800.00").andExpect(status().isNotFound());
        mockMvc.perform(get("/bookings/b1/cancellation").header("Authorization", token("user-b", "USER")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/bookings/b1/cancellation")).andExpect(status().isUnauthorized());
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void unpaidBookingIsCancelledWithoutARefund() throws Exception {
        booking.setStatus(BookingStatus.PENDING);
        booking.setPaymentStatus(PaymentStatus.PENDING);
        cancel("user-a", "CHANGE_OF_PLANS", "0")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refund.status").value("NONE"))
                .andExpect(jsonPath("$.refund.amount").value(0.00));
        verify(flightInventory).releaseSeats("f1", CabinType.ECONOMY, 2);
    }

    @Test
    void bookingPaidAtTheSameMomentIsNotCancelledForNothing() throws Exception {
        booking.setStatus(BookingStatus.PENDING);
        when(bookingAtomic.cancelAtomically(anyString(), anyString(), any(), any(), any(), any())).thenAnswer(i -> {
            booking.setStatus(BookingStatus.CONFIRMED);
            return Optional.empty();
        });
        cancel("user-a", "OTHER", "0").andExpect(status().isConflict());
        verify(flightInventory, never()).releaseSeats(anyString(), any(), anyInt());
    }

    @Test
    void tripThatStartedOrExpiredCannotBeCancelled() throws Exception {
        flight.setDepartureTime(Instant.now().minusSeconds(60));
        cancel("user-a", "OTHER", "0")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This trip has already started, so it cannot be cancelled"));
        booking.setStatus(BookingStatus.EXPIRED);
        cancel("user-a", "OTHER", "0").andExpect(status().isConflict());
        verify(flightInventory, never()).releaseSeats(anyString(), any(), anyInt());
    }

    @Test
    void cancelledHotelGivesBackEveryNight() throws Exception {
        booking.setType(BookingType.HOTEL);
        booking.setHotelId("h1");
        booking.setRoomKey("deluxe");
        booking.setRoomCount(1);
        booking.setCheckIn("2099-01-05");
        booking.setCheckOut("2099-01-07");
        cancel("user-a", "OTHER", "2800.00").andExpect(status().isOk());
        verify(roomInventory).releaseRoomNights("h1", "deluxe", List.of("2099-01-05", "2099-01-06"), 1);
    }

    @Test
    void cancelledBookingCannotBePaid() throws Exception {
        booking.setStatus(BookingStatus.CANCELLED);
        mockMvc.perform(post("/bookings/b1/payments/start").header("Authorization", token("user-a", "USER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This booking was cancelled"));
    }

    @Test
    void refundMovesFromPendingToProcessedToCompleted() throws Exception {
        cancel("user-a", "OTHER", "2800.00").andExpect(status().isOk());
        when(bookingAtomic.findDueRefunds(any(), anyInt())).thenReturn(List.of(booking));
        when(bookingAtomic.claimRefund(any(), any(), any())).thenReturn(true);

        Instant now = Instant.now();
        cancellationServices.moveRefunds(now);
        verify(bookingAtomic).markRefundProcessed(any(), anyString(), any(), any());
        verify(bookingAtomic, never()).completeRefund(any(), any());

        booking.getRefund().setStatus(RefundStatus.PROCESSED);
        cancellationServices.moveRefunds(now);
        verify(bookingAtomic).completeRefund("b1", now);
        verify(bookingAtomic, times(1)).markRefundProcessed(any(), anyString(), any(), any());
    }

    @Test
    void refundTakenByAnotherServerIsNotSentAgain() throws Exception {
        cancel("user-a", "OTHER", "2800.00").andExpect(status().isOk());
        when(bookingAtomic.findDueRefunds(any(), anyInt())).thenReturn(List.of(booking));
        when(bookingAtomic.claimRefund(any(), any(), any())).thenReturn(false);
        cancellationServices.moveRefunds(Instant.now());
        verify(bookingAtomic, never()).markRefundProcessed(any(), any(), any(), any());
    }

    @Test
    void refundThatCannotBeSentStaysPending() throws Exception {
        cancel("user-a", "OTHER", "2800.00").andExpect(status().isOk());
        booking.setPaymentMode(PaymentMode.RAZORPAY_TEST); // no Razorpay keys are set in this test
        when(bookingAtomic.findDueRefunds(any(), anyInt())).thenReturn(List.of(booking));
        when(bookingAtomic.claimRefund(any(), any(), any())).thenReturn(true);
        cancellationServices.moveRefunds(Instant.now());
        verify(bookingAtomic, never()).markRefundProcessed(any(), any(), any(), any());
    }

    @Test
    void onlyAdminSeesTheReasonCounts() throws Exception {
        when(bookingAtomic.countCancelReasons())
                .thenReturn(List.of(new com.makemytrip.demo.dto.CancelReasonCount(CancelReason.WRONG_DATES, 3)));
        mockMvc.perform(get("/admin/bookings/cancel-reasons").header("Authorization", token("user-a", "USER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/bookings/cancel-reasons").header("Authorization", token("admin-1", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reason").value("WRONG_DATES"))
                .andExpect(jsonPath("$[0].count").value(3));
    }

    private ResultActions cancel(String userId, String reason, String amount) throws Exception {
        return mockMvc.perform(post("/bookings/b1/cancel")
                .header("Authorization", token(userId, "USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"" + reason + "\",\"refundAmount\":" + amount + "}"));
    }

    private String token(String userId, String role) {
        return "Bearer " + jwtService.generateToken(new Users(userId, "Test", "User", "t@example.com", "x", role, null));
    }
}
