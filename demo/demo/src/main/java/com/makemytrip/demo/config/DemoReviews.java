package com.makemytrip.demo.config;

import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.Review;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Made-up reviews, so the pages are not empty. The website labels each one "Demo review".
final class DemoReviews {

    private record Sample(int rating, String author, String text) {
    }

    private static final List<Sample> HOTEL = List.of(
            new Sample(5, "Meera K.", "Quiet room and very kind staff. Breakfast was fresh and hot every morning."),
            new Sample(4, "Rohan S.", "Clean rooms and a good location. The lift was slow in the evening."),
            new Sample(3, "Farah A.", "Fine for one night. The room was smaller than I expected, but the bed was comfortable."),
            new Sample(5, "Joseph M.", "We stayed with our parents and everything was easy. We would come back."),
            new Sample(2, "Kavya R.", "The air conditioning was noisy and it took an hour to get it fixed."),
            new Sample(4, "Imran Q.", "Check-in took five minutes. Good value for the price.")
    );

    private static final List<Sample> FLIGHT = List.of(
            new Sample(5, "Nisha P.", "Left on time and landed early. The crew were friendly."),
            new Sample(4, "Arjun V.", "Smooth flight and a clean cabin. Boarding was a little crowded."),
            new Sample(3, "Leena D.", "The flight was fine, but my bag took a long time to arrive."),
            new Sample(4, "Sameer T.", "Enough leg room for a short trip. No problems at all.")
    );

    private DemoReviews() {
    }

    static List<Review> forHotels(List<Hotel> hotels, Instant now) {
        List<Review> reviews = new ArrayList<>();
        for (int h = 0; h < hotels.size(); h++) {
            Hotel hotel = hotels.get(h);
            // Each hotel starts at a different sample, so their ratings are not all the same.
            for (int i = 0; i < 3 + h % 3; i++) {
                reviews.add(review(HOTEL.get((h + i) % HOTEL.size()), BookingType.HOTEL,
                        hotel.getId(), hotel.getName(), i, now));
            }
        }
        return reviews;
    }

    static Review forFlight(int number, String flightNumber, String airline, Instant now) {
        return review(FLIGHT.get(number % FLIGHT.size()), BookingType.FLIGHT,
                flightNumber, airline + " " + flightNumber, number, now);
    }

    private static Review review(Sample sample, BookingType type, String targetId, String name, int i, Instant now) {
        Review review = new Review();
        review.setBookingId("demo-" + targetId + "-" + i);
        review.setUserId("demo-" + sample.author());
        review.setAuthorName(sample.author());
        review.setType(type);
        review.setTargetId(targetId);
        review.setTargetName(name);
        review.setRating(sample.rating());
        review.setText(sample.text());
        review.setCreatedAt(now.minus(Duration.ofDays(5 + 9L * i)));
        review.setDemo(true);
        return review;
    }
}
