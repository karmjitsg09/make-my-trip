package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.SavedItem;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface SavedItemRepositary extends MongoRepository<SavedItem, String> {
    List<SavedItem> findByUserIdOrderBySavedAtDesc(String userId);

    long countByUserId(String userId);
}
