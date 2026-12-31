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

    // Marks this news as sent, in one step. The answer is 0 when it was sent already, so nobody gets it twice.
    @Query("{ '_id': ?0, '$or': [ { 'pushedAt': null }, { 'pushedAt': { '$lt': ?1 } } ] }")
    @Update("{ '$set': { 'pushedAt': ?1 } }")
    long claimPush(String id, Instant newsAt);
}
