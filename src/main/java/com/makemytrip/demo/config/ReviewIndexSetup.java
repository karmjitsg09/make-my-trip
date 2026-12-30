package com.makemytrip.demo.config;

import com.makemytrip.demo.models.Review;
import com.makemytrip.demo.models.ReviewPhoto;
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

@Component
@Order(1)
@ConditionalOnProperty("app.mongo.create-indexes")
public class ReviewIndexSetup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ReviewIndexSetup.class);

    private final MongoTemplate mongoTemplate;

    public ReviewIndexSetup(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            // One review for each booking, even if Send is clicked twice at once
            mongoTemplate.indexOps(Review.class).createIndex(new Index()
                    .on("bookingId", Direction.ASC).unique());
            // The reviews of one hotel or flight number
            mongoTemplate.indexOps(Review.class).createIndex(new Index()
                    .on("type", Direction.ASC).on("targetId", Direction.ASC).on("createdAt", Direction.DESC));
            // The admin's list of reported reviews
            mongoTemplate.indexOps(Review.class).createIndex(new Index().on("needsCheck", Direction.ASC));
            mongoTemplate.indexOps(ReviewPhoto.class).createIndex(new Index().on("reviewId", Direction.ASC));
        } catch (DataAccessException ex) {
            log.error("Could not create the review indexes. Check the database connection.", ex);
        }
    }
}
