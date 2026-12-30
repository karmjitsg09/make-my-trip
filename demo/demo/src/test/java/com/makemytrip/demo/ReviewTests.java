package com.makemytrip.demo;

import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.Review;
import com.makemytrip.demo.models.ReviewPhoto;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.BookingAtomicRepositary;
import com.makemytrip.demo.repositaries.BookingRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.ReviewAtomicRepositary;
import com.makemytrip.demo.repositaries.ReviewPhotoRepositary;
import com.makemytrip.demo.repositaries.ReviewRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.services.JwtService;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReviewTests {

    private static final String GOOD_TEXT = "Clean cabin and we landed early.";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private MongoClient mongoClient;
    @MockitoBean
    private UserRepositary userRepositary;
    @MockitoBean
    private FlightRepositary flightRepositary;
    @MockitoBean
    private BookingRepositary bookingRepositary;
    @MockitoBean
    private BookingAtomicRepositary bookingAtomic;
    @MockitoBean
    private ReviewRepositary reviewRepositary;
    @MockitoBean
    private ReviewAtomicRepositary reviewAtomic;
    @MockitoBean
    private ReviewPhotoRepositary photoRepositary;

    private final List<Review> saved = new ArrayList<>();
    private Booking booking;
    private Flight flight;

    @BeforeEach
    void setUp() {
        saved.clear();
        Instant arrived = Instant.now().minus(Duration.ofHours(2));
        flight = new Flight();
        flight.setId("f1");
        flight.setArrivalTime(arrived);
        when(flightRepositary.findById("f1")).thenAnswer(i -> Optional.of(flight));

        booking = new Booking();
        booking.setId("b1");
        booking.setUserId("user-a");
        booking.setType(BookingType.FLIGHT);
        booking.setFlightId("f1");
        booking.setFlightNumber("NLG101");
        booking.setAirline("Nilgagan Air");
        booking.setArrivalTime(arrived);
        booking.setStatus(BookingStatus.CONFIRMED);
        when(bookingRepositary.findByIdAndUserId(anyString(), anyString())).thenAnswer(i ->
                "b1".equals(i.getArgument(0)) && "user-a".equals(i.getArgument(1))
                        ? Optional.of(booking) : Optional.empty());
        when(userRepositary.findById(anyString())).thenAnswer(i ->
                Optional.of(new Users(i.getArgument(0), "Asha", "Tiwari", "a@example.com", "x", "USER", null)));
        // Copies the database's unique index: one review for each booking.
        when(reviewRepositary.insert(any(Review.class))).thenAnswer(i -> {
            Review review = i.getArgument(0);
            if (saved.stream().anyMatch(r -> r.getBookingId().equals(review.getBookingId()))) {
                throw new DuplicateKeyException("bookingId");
            }
            saved.add(review);
            return review;
        });
        when(reviewRepositary.findById(anyString())).thenAnswer(i ->
                saved.stream().filter(r -> r.getId().equals(i.getArgument(0))).findFirst());
        when(reviewRepositary.findByBookingId(anyString())).thenAnswer(i ->
                saved.stream().filter(r -> r.getBookingId().equals(i.getArgument(0))).findFirst());
    }

    @Test
    void travellerCanReviewAFinishedTrip() throws Exception {
        send("user-a", "5", GOOD_TEXT)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.authorName").value("Asha T."))
                .andExpect(jsonPath("$.targetId").value("NLG101"))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(content().string(not(containsString("user-a"))))
                .andExpect(content().string(not(containsString("b1\""))));
        assertThat(saved).hasSize(1);
    }

    @Test
    void ratingMustBeFromOneToFive() throws Exception {
        for (String rating : List.of("0", "6", "-1", "abc", "")) {
            send("user-a", rating, GOOD_TEXT)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.rating").isNotEmpty());
        }
        assertThat(saved).isEmpty();
    }

    @Test
    void textMustBeLongEnough() throws Exception {
        send("user-a", "5", "   ok   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.text").isNotEmpty());
        send("user-a", "5", "x".repeat(2001)).andExpect(status().isBadRequest());
    }

    @Test
    void secondReviewOfTheSameBookingIsRefusedAndItsPhotosAreDeleted() throws Exception {
        send("user-a", "5", GOOD_TEXT).andExpect(status().isCreated());
        send("user-a", "1", GOOD_TEXT, photo("a.png", png()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You have already reviewed this booking"));
        assertThat(saved).hasSize(1);
        verify(photoRepositary).deleteByReviewId(anyString());
    }

    @Test
    void onlyARealFinishedBookingCanBeReviewed() throws Exception {
        send("user-b", "5", GOOD_TEXT).andExpect(status().isNotFound());
        mockMvc.perform(multipart("/bookings/b1/review").param("rating", "5").param("text", GOOD_TEXT))
                .andExpect(status().isUnauthorized());
        for (BookingStatus state : List.of(BookingStatus.PENDING, BookingStatus.CANCELLED, BookingStatus.EXPIRED)) {
            booking.setStatus(state);
            send("user-a", "5", GOOD_TEXT).andExpect(status().isConflict());
        }
        booking.setStatus(BookingStatus.CONFIRMED);
        flight.setArrivalTime(Instant.now().plusSeconds(600));
        send("user-a", "5", GOOD_TEXT)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You can review this after your trip"));
        assertThat(saved).isEmpty();
    }

    @Test
    void hotelCanBeReviewedFromTheCheckOutDay() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        booking.setType(BookingType.HOTEL);
        booking.setHotelId("h1");
        booking.setHotelName("Sea Breeze Stay");
        booking.setCheckOut(today.plusDays(1).toString());
        send("user-a", "4", GOOD_TEXT).andExpect(status().isConflict());
        booking.setCheckOut(today.toString());
        send("user-a", "4", GOOD_TEXT)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.targetId").value("h1"))
                .andExpect(jsonPath("$.targetName").value("Sea Breeze Stay"));
    }

    @Test
    void photosAreCheckedByTheirRealContent() throws Exception {
        send("user-a", "5", GOOD_TEXT, photo("a.png", png()), photo("b.png", png()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photoIds.length()").value(2));
        saved.clear();
        send("user-a", "5", GOOD_TEXT, photo("a.png", png()), photo("holiday.jpg", "not a picture".getBytes()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Photo 2")));
        MockMultipartFile p = photo("a.png", png());
        send("user-a", "5", GOOD_TEXT, p, p, p, p, p)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.photos").isNotEmpty());
        assertThat(saved).isEmpty();
    }

    @Test
    void nobodyCanVoteForOrReportTheirOwnReview() throws Exception {
        String id = review();
        mockMvc.perform(post("/reviews/" + id + "/helpful").header("Authorization", token("user-a", "USER")))
                .andExpect(status().isConflict());
        flag(id, "user-a", "{\"reason\":\"SPAM\"}").andExpect(status().isConflict());
        verify(reviewAtomic, never()).addHelpful(any(), any());
        verify(reviewAtomic, never()).addFlag(any(), any());
    }

    @Test
    void votingReportingAndReplyingNeedALogin() throws Exception {
        String id = review();
        mockMvc.perform(post("/reviews/" + id + "/helpful")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/reviews/" + id + "/replies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"Thanks\"}")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/reviews/" + id + "/flag").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"SPAM\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void reportNeedsAReason() throws Exception {
        flag(review(), "user-b", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.reason").value("Choose a reason"));
    }

    @Test
    void emptyReplyIsRefused() throws Exception {
        mockMvc.perform(post("/reviews/" + review() + "/replies").header("Authorization", token("user-b", "USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.text").isNotEmpty());
        verify(reviewAtomic, never()).addReply(any(), any());
    }

    @Test
    void removedReviewCannotBeUsed() throws Exception {
        String id = review();
        saved.get(0).setRemoved(true);
        mockMvc.perform(post("/reviews/" + id + "/helpful").header("Authorization", token("user-b", "USER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void everyoneCanReadReviewsButWrongFiltersAreRefused() throws Exception {
        String base = "/reviews?type=HOTEL&target=h1";
        mockMvc.perform(get(base)).andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(0));
        mockMvc.perform(get(base + "&sort=helpful&stars=5&withPhotos=true")).andExpect(status().isOk());
        mockMvc.perform(get(base + "&sort=worst")).andExpect(status().isBadRequest());
        mockMvc.perform(get(base + "&stars=6")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/reviews")).andExpect(status().isBadRequest());
    }

    @Test
    void photoIsHiddenWhenItsReviewIsRemoved() throws Exception {
        String id = review();
        when(photoRepositary.findById("p1")).thenReturn(Optional.of(new ReviewPhoto("p1", id, new byte[]{1, 2})));
        mockMvc.perform(get("/reviews/photos/p1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        saved.get(0).setRemoved(true);
        mockMvc.perform(get("/reviews/photos/p1")).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminsCanModerate() throws Exception {
        String id = review();
        String body = "{\"action\":\"REMOVE\"}";
        for (String user : new String[]{null, "user-b"}) {
            int expected = user == null ? 401 : 403;
            String auth = user == null ? "" : token(user, "USER");
            mockMvc.perform(withAuth(get("/admin/reviews/flagged"), auth)).andExpect(status().is(expected));
            mockMvc.perform(withAuth(post("/admin/reviews/" + id + "/moderation")
                    .contentType(MediaType.APPLICATION_JSON).content(body), auth)).andExpect(status().is(expected));
            mockMvc.perform(withAuth(delete("/admin/reviews/" + id + "/replies/r1"), auth))
                    .andExpect(status().is(expected));
        }
        verify(reviewAtomic, never()).moderate(any(), any(), any());
        when(reviewAtomic.moderate(any(), any(), any())).thenReturn(true);
        mockMvc.perform(withAuth(post("/admin/reviews/" + id + "/moderation")
                .contentType(MediaType.APPLICATION_JSON).content(body), token("admin-1", "ADMIN")))
                .andExpect(status().isNoContent());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder withAuth(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String auth) {
        return auth.isEmpty() ? request : request.header("Authorization", auth);
    }

    private String review() throws Exception {
        send("user-a", "5", GOOD_TEXT).andExpect(status().isCreated());
        return saved.get(0).getId();
    }

    private ResultActions flag(String id, String userId, String body) throws Exception {
        return mockMvc.perform(post("/reviews/" + id + "/flag").header("Authorization", token(userId, "USER"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions send(String userId, String rating, String text, MockMultipartFile... photos)
            throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/bookings/b1/review");
        for (MockMultipartFile photo : photos) {
            request.file(photo);
        }
        return mockMvc.perform(request.param("rating", rating).param("text", text)
                .header("Authorization", token(userId, "USER")));
    }

    private MockMultipartFile photo(String name, byte[] data) {
        return new MockMultipartFile("photos", name, "image/png", data);
    }

    private byte[] png() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    private String token(String userId, String role) {
        return "Bearer " + jwtService.generateToken(new Users(userId, "Asha", "Tiwari", "a@example.com", "x", role, null));
    }
}
