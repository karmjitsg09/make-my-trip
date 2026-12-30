package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.AdminBookingSearchRequest;
import com.makemytrip.demo.dto.BookingResponse;
import com.makemytrip.demo.dto.ConfirmPaymentRequest;
import com.makemytrip.demo.dto.FlightBookingRequest;
import com.makemytrip.demo.dto.HotelBookingRequest;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.PaymentStartResponse;
import com.makemytrip.demo.dto.TravellerRequest;
import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.FlightStatus;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.PaymentMode;
import com.makemytrip.demo.models.PaymentStatus;
import com.makemytrip.demo.models.PriceBreakdown;
import com.makemytrip.demo.models.PriceLine;
import com.makemytrip.demo.models.PriceQuote;
import com.makemytrip.demo.models.RoomType;
import com.makemytrip.demo.models.Traveller;
import com.makemytrip.demo.repositaries.BookingAtomicRepositary;
import com.makemytrip.demo.repositaries.BookingRepositary;
import com.makemytrip.demo.repositaries.FlightInventoryRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import com.makemytrip.demo.repositaries.RoomInventoryRepositary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BookingServices {

    private static final Logger log = LoggerFactory.getLogger(BookingServices.class);
    private static final BigDecimal TAX_RATE = new BigDecimal("0.12");
    private static final DateTimeFormatter REF_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final int EXPIRY_BATCH_SIZE = 50;

    private final BookingRepositary bookingRepositary;
    private final BookingAtomicRepositary bookingAtomic;
    private final FlightRepositary flightRepositary;
    private final FlightInventoryRepositary flightInventory;
    private final FlightServices flightServices;
    private final HotelServices hotelServices;
    private final PriceFreezeServices priceFreezes;
    private final FlightStatusServices flightStatus;
    private final RoomInventoryRepositary roomInventory;
    private final PaymentService paymentService;
    private final long holdMinutes;

    public BookingServices(
            BookingRepositary bookingRepositary,
            BookingAtomicRepositary bookingAtomic,
            FlightRepositary flightRepositary,
            FlightInventoryRepositary flightInventory,
            FlightServices flightServices,
            HotelServices hotelServices,
            PriceFreezeServices priceFreezes,
            FlightStatusServices flightStatus,
            RoomInventoryRepositary roomInventory,
            PaymentService paymentService,
            @Value("${app.booking.hold-minutes:10}") long holdMinutes
    ) {
        this.bookingRepositary = bookingRepositary;
        this.bookingAtomic = bookingAtomic;
        this.flightRepositary = flightRepositary;
        this.flightInventory = flightInventory;
        this.flightServices = flightServices;
        this.hotelServices = hotelServices;
        this.priceFreezes = priceFreezes;
        this.flightStatus = flightStatus;
        this.roomInventory = roomInventory;
        this.paymentService = paymentService;
        this.holdMinutes = holdMinutes;
    }

    public BookingResponse createFlightBooking(String userId, FlightBookingRequest request) {
        if (request.travellers().size() != request.seatCount()) {
            throw badRequest("Number of travellers must match the number of seats");
        }

        Instant now = Instant.now();
        Flight flight = flightRepositary.findById(request.flightId())
                .filter(Flight::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found"));

        if (flight.getStatus() != FlightStatus.SCHEDULED && flight.getStatus() != FlightStatus.DELAYED) {
            throw conflict("This flight is not open for booking");
        }
        if (!flight.getDepartureTime().isAfter(now)) {
            throw conflict("This flight has already departed");
        }

        Cabin cabin = flight.getCabins().stream()
                .filter(c -> c.getType() == request.cabinType())
                .findFirst()
                .orElseThrow(() -> badRequest("This flight does not offer " + request.cabinType()));

        List<SeatPlan.Seat> seats = chosenSeats(request, cabin);
        List<String> seatNumbers = seats.stream().map(SeatPlan.Seat::number).toList();
        PriceQuote today = flightServices.quote(flight, cabin);
        PriceQuote quote = priceFreezes.cheapest(userId, BookingType.FLIGHT, flight.getId(),
                request.cabinType().name(), null, null, today);
        reserveSeats(flight.getId(), request, seatNumbers);

        try {
            PriceBreakdown breakdown = calculatePrice(quote, request.seatCount(), seatLines(seats));
            Booking booking = new Booking();
            booking.setReference(newReference(now));
            booking.setUserId(userId);
            booking.setType(BookingType.FLIGHT);
            booking.setFlightId(flight.getId());
            booking.setFlightNumber(flight.getFlightNumber());
            booking.setAirline(flight.getAirline());
            booking.setFromCode(flight.getFromCode());
            booking.setToCode(flight.getToCode());
            booking.setDepartureTime(flight.getDepartureTime());
            booking.setArrivalTime(flight.getArrivalTime());
            booking.setCabinType(request.cabinType());
            booking.setSeatCount(request.seatCount());
            booking.setSeats(seatNumbers);
            booking.setTravellers(toTravellers(request.travellers()));
            booking.setPriceBreakdown(breakdown);
            booking.setTotalAmount(breakdown.getTotalAmount());
            booking.setStatus(BookingStatus.PENDING);
            booking.setPaymentStatus(PaymentStatus.PENDING);
            booking.setCreatedAt(now);
            booking.setHoldExpiresAt(now.plus(holdMinutes, ChronoUnit.MINUTES));
            booking.setInventoryReleased(false);
            breakdown.setFrozen(quote != today);
            Booking saved = bookingRepositary.save(booking);
            flightServices.recordSoldSeats(flight, request.cabinType(), request.seatCount());
            return BookingResponse.from(saved);
        } catch (RuntimeException ex) {
            releaseSeats(flight.getId(), request.cabinType(), request.seatCount(), seatNumbers);
            throw ex;
        }
    }

    // Choosing a seat is optional. Without one, the seat is given at check-in.
    private List<SeatPlan.Seat> chosenSeats(FlightBookingRequest request, Cabin cabin) {
        if (request.seats() == null || request.seats().isEmpty()) {
            return List.of();
        }
        List<String> numbers = request.seats().stream().map(s -> s.trim().toUpperCase(Locale.ROOT)).toList();
        if (numbers.size() != request.seatCount() || new HashSet<>(numbers).size() != numbers.size()) {
            throw badRequest("Choose one seat for each traveller");
        }
        List<SeatPlan.Seat> plan = SeatPlan.seats(cabin.getType(), cabin.getTotalSeats());
        return numbers.stream().map(number -> plan.stream().filter(s -> s.number().equals(number)).findFirst()
                .orElseThrow(() -> badRequest("Seat " + number + " is not in this cabin"))).toList();
    }

    private void reserveSeats(String flightId, FlightBookingRequest request, List<String> seatNumbers) {
        if (seatNumbers.isEmpty()) {
            if (!flightInventory.tryReserveSeats(flightId, request.cabinType(), request.seatCount())) {
                throw conflict("Not enough seats left in " + request.cabinType());
            }
        } else if (!flightInventory.tryReserveChosenSeats(flightId, request.cabinType(), seatNumbers)) {
            throw conflict("Someone has just taken one of these seats. Please choose again.");
        }
    }

    private void releaseSeats(String flightId, CabinType cabin, int count, List<String> seatNumbers) {
        if (seatNumbers == null || seatNumbers.isEmpty()) {
            flightInventory.releaseSeats(flightId, cabin, count);
        } else {
            flightInventory.releaseChosenSeats(flightId, cabin, seatNumbers);
        }
    }

    private List<PriceLine> seatLines(List<SeatPlan.Seat> seats) {
        BigDecimal fees = seats.stream().map(SeatPlan.Seat::fee).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (fees.signum() == 0) {
            return List.of();
        }
        String numbers = String.join(", ", seats.stream().map(SeatPlan.Seat::number).toList());
        return List.of(new PriceLine((seats.size() == 1 ? "Seat " : "Seats ") + numbers, fees));
    }

    public BookingResponse createHotelBooking(String userId, HotelBookingRequest request) {
        HotelServices.Stay stay = hotelServices.stay(
                request.hotelId(), request.roomTypeName(), request.checkIn(), request.checkOut());
        Hotel hotel = stay.hotel();
        RoomType room = stay.room();
        String requestedRoomKey = HotelServices.roomKey(room.getName());

        int maxGuests = request.roomCount() * room.getCapacity();
        if (request.travellers().size() > maxGuests) {
            throw badRequest("Selected rooms fit at most " + maxGuests + " guests");
        }

        List<String> nights = stay.nights();
        PriceQuote quote = priceFreezes.cheapest(userId, BookingType.HOTEL, hotel.getId(), room.getName(),
                request.checkIn().toString(), request.checkOut().toString(), stay.quote());
        boolean reserved = roomInventory.tryReserveRoomNights(
                hotel.getId(), requestedRoomKey, nights, request.roomCount(), room.getTotalRooms());
        if (!reserved) {
            throw conflict("Not enough rooms available for the selected dates");
        }

        Instant now = Instant.now();
        try {
            PriceBreakdown breakdown = calculatePrice(quote, request.roomCount(), List.of());
            Booking booking = new Booking();
            booking.setReference(newReference(now));
            booking.setUserId(userId);
            booking.setType(BookingType.HOTEL);
            booking.setHotelId(hotel.getId());
            booking.setHotelName(hotel.getName());
            booking.setCity(hotel.getCity());
            booking.setRoomTypeName(room.getName());
            booking.setRoomKey(requestedRoomKey);
            booking.setRoomCount(request.roomCount());
            booking.setCheckIn(request.checkIn().toString());
            booking.setCheckOut(request.checkOut().toString());
            booking.setGuestCount(request.travellers().size());
            booking.setTravellers(toTravellers(request.travellers()));
            booking.setPriceBreakdown(breakdown);
            booking.setTotalAmount(breakdown.getTotalAmount());
            booking.setStatus(BookingStatus.PENDING);
            booking.setPaymentStatus(PaymentStatus.PENDING);
            booking.setCreatedAt(now);
            booking.setHoldExpiresAt(now.plus(holdMinutes, ChronoUnit.MINUTES));
            booking.setInventoryReleased(false);
            breakdown.setFrozen(quote != stay.quote());
            Booking saved = bookingRepositary.save(booking);
            hotelServices.recordBookedRooms(stay, request.roomCount());
            return BookingResponse.from(saved);
        } catch (RuntimeException ex) {
            roomInventory.releaseRoomNights(hotel.getId(), requestedRoomKey, nights, request.roomCount());
            throw ex;
        }
    }

    public PageResponse<BookingResponse> listMine(String userId, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw badRequest("Page must be 0 or more and size must be from 1 to 50");
        }
        Page<Booking> result = bookingRepositary.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page, size));
        List<BookingResponse> items = result.getContent().stream().map(BookingResponse::from).toList();
        return PageResponse.of(items, page, size, result.getTotalElements());
    }

    public BookingResponse getMine(String userId, String bookingId) {
        return BookingResponse.from(findOwnedBookingOrThrow(userId, bookingId));
    }

    public PaymentStartResponse startPayment(String userId, String bookingId) {
        Booking booking = findOwnedBookingOrThrow(userId, bookingId);
        Instant now = Instant.now();

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            throw conflict("This booking is already paid and confirmed");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw conflict("This booking was cancelled");
        }
        if (booking.getStatus() != BookingStatus.PENDING || !booking.getHoldExpiresAt().isAfter(now)) {
            expireOne(booking.getId(), now);
            throw conflict("Your booking hold has expired. Please create a new booking.");
        }

        PaymentMode mode = paymentService.getMode();
        String orderId = booking.getPaymentOrderId();
        if (orderId == null || booking.getPaymentMode() != mode) {
            orderId = paymentService.createOrderId(booking);
            orderId = bookingAtomic.savePaymentOrder(booking.getId(), userId, mode, orderId)
                    .map(Booking::getPaymentOrderId)
                    .orElseGet(() -> existingOrderId(userId, bookingId, mode));
        }

        return new PaymentStartResponse(
                booking.getId(),
                booking.getReference(),
                mode,
                paymentService.getLabel(),
                orderId,
                paymentService.getPublicKeyId(),
                paymentService.toPaise(booking.getTotalAmount()),
                booking.getTotalAmount(),
                "INR",
                booking.getHoldExpiresAt()
        );
    }

    // Pay was clicked twice at the same moment: use the order that was saved first.
    private String existingOrderId(String userId, String bookingId, PaymentMode mode) {
        Booking latest = findOwnedBookingOrThrow(userId, bookingId);
        if (latest.getStatus() == BookingStatus.PENDING && latest.getPaymentMode() == mode
                && latest.getPaymentOrderId() != null) {
            return latest.getPaymentOrderId();
        }
        throw conflict("This booking can no longer be paid");
    }

    public BookingResponse confirmPayment(String userId, String bookingId, ConfirmPaymentRequest request) {
        Booking booking = findOwnedBookingOrThrow(userId, bookingId);

        // Confirming twice returns the already confirmed booking without charging again.
        if (booking.getStatus() == BookingStatus.CONFIRMED && booking.getPaymentStatus() == PaymentStatus.PAID) {
            return BookingResponse.from(booking);
        }

        Instant now = Instant.now();
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw conflict("This booking was cancelled");
        }
        if (booking.getStatus() != BookingStatus.PENDING || !booking.getHoldExpiresAt().isAfter(now)) {
            expireOne(booking.getId(), now);
            throw conflict("Your booking hold has expired. Please create a new booking.");
        }
        if (booking.getPaymentOrderId() == null || booking.getPaymentMode() == null) {
            throw badRequest("Start payment before confirming");
        }

        String paymentId;
        if (booking.getPaymentMode() == PaymentMode.RAZORPAY_TEST) {
            if (isBlank(request.razorpayOrderId()) || isBlank(request.razorpayPaymentId())
                    || isBlank(request.razorpaySignature())) {
                throw badRequest("Razorpay order id, payment id and signature are required");
            }
            if (!booking.getPaymentOrderId().equals(request.razorpayOrderId().trim())) {
                throw badRequest("Payment order does not match this booking");
            }
            if (!paymentService.verifySignature(
                    request.razorpayOrderId().trim(),
                    request.razorpayPaymentId().trim(),
                    request.razorpaySignature())) {
                throw badRequest("Invalid payment signature");
            }
            paymentId = request.razorpayPaymentId().trim();
        } else {
            if (!Boolean.TRUE.equals(request.demoPayment())) {
                throw badRequest("Set demoPayment to true to confirm a Demo payment");
            }
            paymentId = paymentService.newDemoPaymentId();
        }

        return bookingAtomic.confirmBookingAtomically(booking.getId(), userId, now, paymentId)
                .map(confirmed -> {
                    if (confirmed.getType() == BookingType.FLIGHT) {
                        flightStatus.trackAfterPayment(userId, confirmed.getFlightId());
                    }
                    return BookingResponse.from(confirmed);
                })
                .orElseGet(() -> {
                    Booking latest = findOwnedBookingOrThrow(userId, bookingId);
                    if (latest.getStatus() == BookingStatus.CONFIRMED
                            && latest.getPaymentStatus() == PaymentStatus.PAID) {
                        return BookingResponse.from(latest);
                    }
                    throw conflict("Your booking hold expired before payment was confirmed. Please create a new booking.");
                });
    }

    public PageResponse<BookingResponse> listAdmin(AdminBookingSearchRequest request) {
        List<BookingResponse> items = bookingAtomic.findAdmin(request).stream().map(BookingResponse::from).toList();
        return PageResponse.of(items, request.page(), request.size(), bookingAtomic.countAdmin(request));
    }

    public int expireOverdueBookings(Instant now) {
        List<String> ids = bookingAtomic.findExpiredPendingIds(now, EXPIRY_BATCH_SIZE);
        int expired = 0;
        for (String id : ids) {
            if (expireOne(id, now)) {
                expired++;
            }
        }
        return expired;
    }

    // Only the caller that atomically flips PENDING -> EXPIRED (inventoryReleased=true) returns seats/rooms.
    public boolean expireOne(String bookingId, Instant now) {
        return bookingAtomic.claimExpiredBooking(bookingId, now).map(claimed -> {
            releaseInventory(claimed);
            return true;
        }).orElse(false);
    }

    // Gives the seats or rooms back. Call it only after an atomic update won the booking.
    void releaseInventory(Booking booking) {
        if (booking.getType() == BookingType.FLIGHT) {
            releaseSeats(booking.getFlightId(), booking.getCabinType(), booking.getSeatCount(), booking.getSeats());
        } else {
            List<String> nights = HotelServices.stayNights(
                    LocalDate.parse(booking.getCheckIn()), LocalDate.parse(booking.getCheckOut()));
            roomInventory.releaseRoomNights(
                    booking.getHotelId(), booking.getRoomKey(), nights, booking.getRoomCount());
        }
        rememberFreedPrice(booking);
    }

    // Called after the seats or rooms came back, so a price that falls is remembered too.
    // The booking is already cancelled or expired, so a problem here is only written in the log.
    private void rememberFreedPrice(Booking booking) {
        try {
            if (booking.getType() == BookingType.FLIGHT) {
                flightRepositary.findById(booking.getFlightId()).ifPresent(flight ->
                        flightServices.recordFreedSeats(flight, booking.getCabinType(), booking.getSeatCount()));
            } else {
                hotelServices.recordFreedRooms(booking.getHotelId(), booking.getRoomKey(), HotelServices.stayNights(
                                LocalDate.parse(booking.getCheckIn()), LocalDate.parse(booking.getCheckOut())),
                        booking.getRoomCount());
            }
        } catch (RuntimeException ex) {
            log.warn("Could not save the price after booking {}: {}", booking.getReference(), ex.getMessage());
        }
    }

    static PriceBreakdown calculatePrice(PriceQuote quote, int quantity, List<PriceLine> extras) {
        BigDecimal unitPrice = quote.getStandardPrice();
        int nights = quote.getNights();
        List<PriceLine> lines = new ArrayList<>();
        for (PriceLine line : quote.getAdjustments()) {
            lines.add(new PriceLine(line.getLabel(), line.getAmount().multiply(BigDecimal.valueOf(quantity))));
        }
        lines.addAll(extras);
        BigDecimal baseAmount = unitPrice
                .multiply(BigDecimal.valueOf(quantity))
                .multiply(BigDecimal.valueOf(nights))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal beforeTax = lines.stream().map(PriceLine::getAmount).reduce(baseAmount, BigDecimal::add);
        BigDecimal taxesAndFees = beforeTax.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = beforeTax.add(taxesAndFees).setScale(2, RoundingMode.HALF_UP);
        return new PriceBreakdown(unitPrice, quantity, nights, baseAmount, lines, taxesAndFees, totalAmount, "INR", false);
    }

    private List<Traveller> toTravellers(List<TravellerRequest> requests) {
        return requests.stream()
                .map(t -> new Traveller(
                        t.firstName().trim(),
                        t.lastName() != null ? t.lastName().trim() : null,
                        t.age()))
                .toList();
    }

    private String newReference(Instant now) {
        String datePart = REF_DATE.format(now.atZone(FlightSearchRepositary.INDIA).toLocalDate());
        String randomPart = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "MMT-" + datePart + "-" + randomPart;
    }

    // Returns 404 for both missing bookings and another user's bookings.
    private Booking findOwnedBookingOrThrow(String userId, String bookingId) {
        return bookingRepositary.findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
