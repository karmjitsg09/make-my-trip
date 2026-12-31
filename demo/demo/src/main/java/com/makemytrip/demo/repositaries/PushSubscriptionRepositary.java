package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.PushSubscription;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PushSubscriptionRepositary extends MongoRepository<PushSubscription, String> {
    List<PushSubscription> findByUserIdOrderByCreatedAtAsc(String userId);

    void deleteByEndpointAndUserId(String endpoint, String userId);
}
