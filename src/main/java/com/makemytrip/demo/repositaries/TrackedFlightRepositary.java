package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.TrackedFlight;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.time.Instant;
import java.util.List;

public interface TrackedFlightRepositary extends MongoRepository<TrackedFlight, String> {
    List<TrackedFlight> findByUserIdOrderByStartedAtDesc(String userId);

    long countByUserId(String userId);

    void deleteByUserIdAndFlightId(String userId, String flightId);

    @Query("{ 'userId': ?0 }")
    @Update("{ '$set': { 'seenAt': ?1 } }")
    void markSeen(String userId, Instant now);
}
