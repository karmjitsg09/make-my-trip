package com.makemytrip.demo.config;

import com.makemytrip.demo.models.PriceChange;
import com.makemytrip.demo.models.PriceFreeze;
import com.makemytrip.demo.models.PushSubscription;
import com.makemytrip.demo.models.RecommendationFeedback;
import com.makemytrip.demo.models.SavedItem;
import com.makemytrip.demo.models.TrackedFlight;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import java.time.Duration;

// Indexes for price history, price freezes, tracked flights, notifications, saved items and recommendations
@Component
@Order(1)
@ConditionalOnProperty("app.mongo.create-indexes")
public class ExtrasIndexSetup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ExtrasIndexSetup.class);

    private final MongoTemplate mongoTemplate;

    public ExtrasIndexSetup(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            mongoTemplate.indexOps(PriceChange.class).createIndex(new Index()
                    .on("item", Direction.ASC).on("at", Direction.DESC));
            mongoTemplate.indexOps(PriceFreeze.class).createIndex(new Index()
                    .on("userId", Direction.ASC).on("expiresAt", Direction.ASC));
            // MongoDB deletes a freeze by itself once it has expired.
            mongoTemplate.indexOps(PriceFreeze.class).createIndex(new Index()
                    .on("expiresAt", Direction.ASC).expire(Duration.ZERO));
            mongoTemplate.indexOps(TrackedFlight.class).createIndex(new Index()
                    .on("userId", Direction.ASC).on("startedAt", Direction.DESC));
            mongoTemplate.indexOps(TrackedFlight.class).createIndex(new Index()
                    .on("expiresAt", Direction.ASC).expire(Duration.ZERO));
            mongoTemplate.indexOps(PushSubscription.class).createIndex(new Index().on("userId", Direction.ASC));
            mongoTemplate.indexOps(SavedItem.class).createIndex(new Index()
                    .on("userId", Direction.ASC).on("savedAt", Direction.DESC));
            mongoTemplate.indexOps(SavedItem.class).createIndex(new Index()
                    .on("expiresAt", Direction.ASC).expire(Duration.ZERO));
            mongoTemplate.indexOps(RecommendationFeedback.class).createIndex(new Index().on("userId", Direction.ASC));
        } catch (DataAccessException ex) {
            log.error("Could not create the indexes for the extra features. Check the database connection.", ex);
        }
    }
}
