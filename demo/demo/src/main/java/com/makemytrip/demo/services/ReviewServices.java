package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.BookingReviewResponse;
import com.makemytrip.demo.dto.FlaggedReviewResponse;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.ReviewForm;
import com.makemytrip.demo.dto.ReviewResponse;
import com.makemytrip.demo.dto.ReviewSearchRequest;
import com.makemytrip.demo.dto.ReviewSummary;
import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.FlagReason;
import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.Review;
import com.makemytrip.demo.models.ReviewFlag;
import com.makemytrip.demo.models.ReviewPhoto;
import com.makemytrip.demo.models.ReviewReply;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.BookingRepositary;
import com.makemytrip.demo.repositaries.FlightRepositary;
import com.makemytrip.demo.repositaries.FlightSearchRepositary;
import com.makemytrip.demo.repositaries.ReviewAtomicRepositary;
import com.makemytrip.demo.repositaries.ReviewPhotoRepositary;
import com.makemytrip.demo.repositaries.ReviewRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class ReviewServices {

    private final ReviewRepositary reviewRepositary;
    private final ReviewAtomicRepositary reviewAtomic;
    private final ReviewPhotoRepositary photoRepositary;
    private final BookingRepositary bookingRepositary;
    private final FlightRepositary flightRepositary;
    private final UserRepositary userRepositary;
    private final boolean allowUpcoming;

    public ReviewServices(
            ReviewRepositary reviewRepositary,
            ReviewAtomicRepositary reviewAtomic,
            ReviewPhotoRepositary photoRepositary,
            BookingRepositary bookingRepositary,
            FlightRepositary flightRepositary,
            UserRepositary userRepositary,
            @Value("${app.reviews.allow-upcoming:false}") boolean allowUpcoming
    ) {
        this.reviewRepositary = reviewRepositary;
        this.reviewAtomic = reviewAtomic;
        this.photoRepositary = photoRepositary;
        this.bookingRepositary = bookingRepositary;
        this.flightRepositary = flightRepositary;
        this.userRepositary = userRepositary;
        this.allowUpcoming = allowUpcoming;
    }

    public BookingReviewResponse forBooking(String userId, String bookingId) {
        Booking booking = findOwnedBooking(userId, bookingId);
        Review review = reviewRepositary.findByBookingId(bookingId).orElse(null);
        if (review != null) {
            return new BookingReviewResponse(false, "You have already reviewed this booking",
                    ReviewResponse.from(review, userId));
        }
        String problem = whyNot(booking, Instant.now());
        return new BookingReviewResponse(problem == null, problem, null);
    }

    public ReviewResponse create(String userId, String bookingId, ReviewForm form) {
        Booking booking = findOwnedBooking(userId, bookingId);
        Instant now = Instant.now();
        String problem = whyNot(booking, now);
        if (problem != null) {
            throw conflict(problem);
        }
        boolean isFlight = booking.getType() == BookingType.FLIGHT;
        Review review = new Review();
        review.setId(new ObjectId().toHexString());
        review.setBookingId(bookingId);
        review.setUserId(userId);
        review.setAuthorName(publicName(userId));
        review.setType(booking.getType());
        review.setTargetId(isFlight ? booking.getFlightNumber() : booking.getHotelId());
        review.setTargetName(isFlight
                ? booking.getAirline() + " " + booking.getFlightNumber()
                : booking.getHotelName());
        review.setRating(form.rating());
        review.setText(form.text());
        review.setCreatedAt(now);

        List<ReviewPhoto> photos = cleanPhotos(review.getId(), form.photos());
        review.setPhotoIds(photos.stream().map(ReviewPhoto::getId).toList());
        try {
            photoRepositary.saveAll(photos);
            return ReviewResponse.from(reviewRepositary.insert(review), userId);
        } catch (RuntimeException ex) {
            // The review was not saved, so its photos must not stay behind.
            photoRepositary.deleteByReviewId(review.getId());
            throw ex instanceof DuplicateKeyException ? conflict("You have already reviewed this booking") : ex;
        }
    }

    public PageResponse<ReviewResponse> search(String userId, ReviewSearchRequest request) {
        List<ReviewResponse> items = reviewAtomic.search(request).stream()
                .map(r -> ReviewResponse.from(r, userId)).toList();
        return PageResponse.of(items, request.page(), request.size(), reviewAtomic.count(request));
    }

    public List<ReviewSummary> summaries(BookingType type, List<String> targets) {
        if (targets.isEmpty() || targets.size() > 50) {
            throw badRequest("Ask for 1 to 50 hotels or flights");
        }
        return reviewAtomic.summaries(type, targets);
    }

    public byte[] photo(String photoId) {
        ReviewPhoto photo = photoRepositary.findById(photoId).orElseThrow(() -> notFound("Photo not found"));
        findVisible(photo.getReviewId());
        return photo.getData();
    }

    public ReviewResponse setHelpful(String userId, String reviewId, boolean helpful) {
        if (userId.equals(findVisible(reviewId).getUserId())) {
            throw conflict("You cannot vote for your own review");
        }
        if (helpful) {
            reviewAtomic.addHelpful(reviewId, userId);
        } else {
            reviewAtomic.removeHelpful(reviewId, userId);
        }
        return ReviewResponse.from(findVisible(reviewId), userId);
    }

    public ReviewResponse reply(String userId, String reviewId, String text) {
        findVisible(reviewId);
        ReviewReply reply = new ReviewReply(
                new ObjectId().toHexString(), userId, publicName(userId), text, Instant.now());
        if (!reviewAtomic.addReply(reviewId, reply)) {
            throw conflict("This review cannot take more replies");
        }
        return ReviewResponse.from(findVisible(reviewId), userId);
    }

    public ReviewResponse flag(String userId, String reviewId, FlagReason reason) {
        if (userId.equals(findVisible(reviewId).getUserId())) {
            throw conflict("You cannot report your own review");
        }
        reviewAtomic.addFlag(reviewId, new ReviewFlag(userId, reason, Instant.now()));
        return ReviewResponse.from(findVisible(reviewId), userId);
    }

    public PageResponse<FlaggedReviewResponse> flagged(int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw badRequest("Page must be 0 or more and size must be from 1 to 50");
        }
        List<FlaggedReviewResponse> items = reviewAtomic.findFlagged(page, size).stream()
                .map(FlaggedReviewResponse::from).toList();
        return PageResponse.of(items, page, size, reviewAtomic.countFlagged());
    }

    public void moderate(String reviewId, boolean remove) {
        if (!reviewAtomic.moderate(reviewId, remove, Instant.now())) {
            throw notFound("Review not found");
        }
    }

    public void removeReply(String reviewId, String replyId) {
        if (!reviewAtomic.removeReply(reviewId, replyId)) {
            throw notFound("Reply not found");
        }
    }

    // Returns null when the booking can be reviewed.
    private String whyNot(Booking booking, Instant now) {
        if (booking.getStatus() != BookingStatus.CONFIRMED && booking.getStatus() != BookingStatus.COMPLETED) {
            return "Only a paid booking can be reviewed";
        }
        return allowUpcoming || !now.isBefore(tripEnd(booking)) ? null : "You can review this after your trip";
    }

    // A flight ends when it lands. A hotel stay ends on the check-out day.
    private Instant tripEnd(Booking booking) {
        if (booking.getType() == BookingType.HOTEL) {
            return LocalDate.parse(booking.getCheckOut()).atStartOfDay(FlightSearchRepositary.INDIA).toInstant();
        }
        // The flight's own time, in case it was delayed after booking.
        return flightRepositary.findById(booking.getFlightId()).map(Flight::getArrivalTime)
                .orElse(booking.getArrivalTime());
    }

    private List<ReviewPhoto> cleanPhotos(String reviewId, List<MultipartFile> files) {
        List<ReviewPhoto> photos = new ArrayList<>();
        for (MultipartFile file : files) {
            String name = "Photo " + (photos.size() + 1) + " ";
            try {
                photos.add(new ReviewPhoto(new ObjectId().toHexString(), reviewId, PhotoCleaner.clean(file.getBytes())));
            } catch (PhotoCleaner.BadPhotoException ex) {
                throw badRequest(name + ex.getMessage());
            } catch (IOException ex) {
                throw badRequest(name + "could not be read");
            }
        }
        return photos;
    }

    // First name and one letter, so full names are never public.
    private String publicName(String userId) {
        Users user = userRepositary.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in again"));
        String last = user.getLastname();
        return last == null || last.isBlank()
                ? user.getFirstname()
                : user.getFirstname() + " " + last.trim().substring(0, 1).toUpperCase() + ".";
    }

    private Review findVisible(String reviewId) {
        return reviewRepositary.findById(reviewId).filter(r -> !r.isRemoved())
                .orElseThrow(() -> notFound("Review not found"));
    }

    private Booking findOwnedBooking(String userId, String bookingId) {
        return bookingRepositary.findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> notFound("Booking not found"));
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
