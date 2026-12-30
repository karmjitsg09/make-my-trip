package com.makemytrip.demo.services;

import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.PaymentMode;
import com.makemytrip.demo.models.Refund;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentServiceTests {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void emptyKeysUseDemoPaymentMode() {
        PaymentService service = new PaymentService(objectMapper, "", "");
        assertThat(service.getMode()).isEqualTo(PaymentMode.DEMO);
        assertThat(service.getLabel()).isEqualTo("Demo payment");
        assertThat(service.getPublicKeyId()).isNull();
    }

    @Test
    void refusesLiveRazorpayKey() {
        assertThatThrownBy(() -> new PaymentService(objectMapper, "rzp_live_123456", "secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("rzp_test_");
    }

    @Test
    void refusesWhenOnlyOneRazorpayKeyIsSet() {
        assertThatThrownBy(() -> new PaymentService(objectMapper, "rzp_test_123456", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("both");
    }

    @Test
    void verifiesValidSignatureAndRejectsWrongSignature() {
        String secret = "test_secret_abc";
        PaymentService service = new PaymentService(objectMapper, "rzp_test_123456", secret);

        String orderId = "order_test_1";
        String paymentId = "pay_test_1";
        String validSig = PaymentService.computeHmacHex(orderId + "|" + paymentId, secret);

        assertThat(service.verifySignature(orderId, paymentId, validSig)).isTrue();
        assertThat(service.verifySignature(orderId, paymentId, "wrong_signature")).isFalse();
        assertThat(service.verifySignature(orderId, "pay_other", validSig)).isFalse();
    }

    @Test
    void refundIsSentToRazorpayWithTheSameKeyEveryTime() throws Exception {
        List<String> requests = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("X-Refund-Idempotency") + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] answer = "{\"id\":\"rfnd_1\",\"status\":\"processed\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        server.start();
        try {
            PaymentService service = new PaymentService(objectMapper, "rzp_test_123456", "secret",
                    "http://127.0.0.1:" + server.getAddress().getPort());
            assertThat(service.sendRefund(razorpayBooking())).isEqualTo("rfnd_1");
            service.sendRefund(razorpayBooking());
        } finally {
            server.stop(0);
        }
        assertThat(requests).hasSize(2).containsOnly("POST /payments/pay_1/refund refund-booking-1 {\"amount\":280050}");
    }

    @Test
    void refundRefusedByRazorpayThrows() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(400, -1);
            exchange.close();
        });
        server.start();
        try {
            PaymentService service = new PaymentService(objectMapper, "rzp_test_123456", "secret",
                    "http://127.0.0.1:" + server.getAddress().getPort());
            assertThatThrownBy(() -> service.sendRefund(razorpayBooking())).isInstanceOf(RuntimeException.class);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void demoRefundNeverContactsRazorpay() {
        Booking booking = razorpayBooking();
        booking.setPaymentMode(PaymentMode.DEMO);
        assertThat(new PaymentService(objectMapper, "", "").sendRefund(booking)).startsWith("demo_refund_");
    }

    private Booking razorpayBooking() {
        Refund refund = new Refund();
        refund.setAmount(new BigDecimal("2800.50"));
        Booking booking = new Booking();
        booking.setId("booking-1");
        booking.setPaymentMode(PaymentMode.RAZORPAY_TEST);
        booking.setPaymentId("pay_1");
        booking.setRefund(refund);
        return booking;
    }
}
