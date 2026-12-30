package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.PriceChange;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

@Repository
public class PriceHistoryRepositary {

    private static final int MOST_CHANGES = 100;

    private final MongoTemplate mongoTemplate;

    public PriceHistoryRepositary(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public void save(PriceChange change) {
        mongoTemplate.insert(change);
    }

    // The latest changes, oldest first
    public List<PriceChange> find(String item) {
        List<PriceChange> latest = mongoTemplate.find(new Query(Criteria.where("item").is(item))
                .with(Sort.by(Sort.Direction.DESC, "at", "_id")).limit(MOST_CHANGES), PriceChange.class);
        Collections.reverse(latest);
        return latest;
    }
}
