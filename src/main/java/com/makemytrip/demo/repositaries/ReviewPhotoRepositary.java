package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.ReviewPhoto;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReviewPhotoRepositary extends MongoRepository<ReviewPhoto, String> {
    void deleteByReviewId(String reviewId);
}
