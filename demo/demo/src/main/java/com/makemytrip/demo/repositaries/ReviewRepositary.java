package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.Review;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ReviewRepositary extends MongoRepository<Review, String> {
    Optional<Review> findByBookingId(String bookingId);
}
