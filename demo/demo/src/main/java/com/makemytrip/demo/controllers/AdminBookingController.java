package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.AdminBookingSearchRequest;
import com.makemytrip.demo.dto.BookingResponse;
import com.makemytrip.demo.dto.CancelReasonCount;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.services.BookingServices;
import com.makemytrip.demo.services.CancellationServices;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/bookings")
public class AdminBookingController {

    private final BookingServices bookingServices;
    private final CancellationServices cancellationServices;

    public AdminBookingController(BookingServices bookingServices, CancellationServices cancellationServices) {
        this.bookingServices = bookingServices;
        this.cancellationServices = cancellationServices;
    }

    @GetMapping
    public ResponseEntity<PageResponse<BookingResponse>> list(@Valid @ModelAttribute AdminBookingSearchRequest request) {
        return ResponseEntity.ok(bookingServices.listAdmin(request));
    }

    // Most common reason first
    @GetMapping("/cancel-reasons")
    public ResponseEntity<List<CancelReasonCount>> cancelReasons() {
        return ResponseEntity.ok(cancellationServices.countReasons());
    }
}
