package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.RecommendationFeedback;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface RecommendationFeedbackRepositary extends MongoRepository<RecommendationFeedback, String> {
    List<RecommendationFeedback> findByUserId(String userId);

    void deleteByUserIdAndHelpfulFalse(String userId);
}
