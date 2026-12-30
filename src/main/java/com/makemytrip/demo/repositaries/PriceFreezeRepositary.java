package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.PriceFreeze;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface PriceFreezeRepositary extends MongoRepository<PriceFreeze, String> {
    List<PriceFreeze> findByUserIdAndExpiresAtAfterOrderByExpiresAt(String userId, Instant now);

    long countByUserIdAndExpiresAtAfter(String userId, Instant now);

    void deleteByIdAndUserId(String id, String userId);
}
