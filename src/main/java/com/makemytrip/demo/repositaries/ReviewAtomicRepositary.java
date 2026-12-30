package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.dto.ReviewSearchRequest;
import com.makemytrip.demo.dto.ReviewSummary;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Review;
import com.makemytrip.demo.models.ReviewFlag;
import com.makemytrip.demo.models.ReviewReply;
import org.bson.Document;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

// Searches and one-step updates, so votes and replies made at the same moment are never lost.
@Repository
public class ReviewAtomicRepositary {

    private static final int MAX_REPLIES = 50;
    private static final Map<String, Sort> SORTS = Map.of(
            "helpful", Sort.by(Sort.Direction.DESC, "helpfulCount", "createdAt", "id"),
            "newest", Sort.by(Sort.Direction.DESC, "createdAt", "id"),
            "highest", Sort.by(Sort.Direction.DESC, "rating", "createdAt", "id")
    );

    private final MongoTemplate mongoTemplate;

    public ReviewAtomicRepositary(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public List<Review> search(ReviewSearchRequest request) {
        Query query = new Query(filters(request))
                .with(PageRequest.of(request.page(), request.size(), SORTS.get(request.sort())));
        return mongoTemplate.find(query, Review.class);
    }

    public long count(ReviewSearchRequest request) {
        return mongoTemplate.count(new Query(filters(request)), Review.class);
    }

    // The database counts each star rating. Hotels and flights without reviews are left out.
    public List<ReviewSummary> summaries(BookingType type, Collection<String> targets) {
        Aggregation steps = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("type").is(type).and("targetId").in(targets).and("removed").is(false)),
                Aggregation.group("targetId", "rating", "demo").count().as("count"));
        List<Document> rows = mongoTemplate.aggregate(steps, Review.class, Document.class).getMappedResults();
        List<ReviewSummary> result = new ArrayList<>();
        for (String target : targets.stream().distinct().toList()) {
            long[] stars = new long[5];
            long demo = 0;
            for (Document row : rows) {
                Document key = row.get("_id", Document.class);
                if (!target.equals(key.getString("targetId"))) {
                    continue;
                }
                long count = row.get("count", Number.class).longValue();
                stars[key.getInteger("rating") - 1] += count;
                demo += key.getBoolean("demo", false) ? count : 0;
            }
            long total = 0;
            long points = 0;
            for (int i = 0; i < 5; i++) {
                total += stars[i];
                points += stars[i] * (i + 1);
            }
            if (total > 0) {
                double average = Math.round(points * 10.0 / total) / 10.0;
                result.add(new ReviewSummary(target, average, total,
                        Arrays.stream(stars).boxed().toList(), demo));
            }
        }
        return result;
    }

    // Does nothing if this person already voted.
    public void addHelpful(String id, String userId) {
        update(Criteria.where("_id").is(id).and("removed").is(false).and("helpfulBy").ne(userId),
                new Update().push("helpfulBy", userId).inc("helpfulCount", 1));
    }

    public void removeHelpful(String id, String userId) {
        update(Criteria.where("_id").is(id).and("helpfulBy").is(userId),
                new Update().pull("helpfulBy", userId).inc("helpfulCount", -1));
    }

    // Returns false when the review is gone or already has the most replies allowed.
    public boolean addReply(String id, ReviewReply reply) {
        return update(Criteria.where("_id").is(id).and("removed").is(false)
                        .and("replies." + (MAX_REPLIES - 1)).exists(false),
                new Update().push("replies", reply));
    }

    // Each person can report a review once.
    public void addFlag(String id, ReviewFlag flag) {
        update(Criteria.where("_id").is(id).and("removed").is(false).and("flags.userId").ne(flag.getUserId()),
                new Update().push("flags", flag).set("needsCheck", true));
    }

    public List<Review> findFlagged(int page, int size) {
        return mongoTemplate.find(new Query(flagged())
                .with(PageRequest.of(page, size, Sort.by("createdAt", "id"))), Review.class);
    }

    public long countFlagged() {
        return mongoTemplate.count(new Query(flagged()), Review.class);
    }

    // The old reports stay saved, so the same person cannot report a kept review again and again.
    public boolean moderate(String id, Boolean remove, Instant now) {
        return update(Criteria.where("_id").is(id),
                new Update().set("needsCheck", false).set("removed", remove).set("moderatedAt", now));
    }

    public boolean removeReply(String id, String replyId) {
        return update(Criteria.where("_id").is(id).and("replies.replyId").is(replyId),
                new Update().pull("replies", new Document("replyId", replyId)));
    }

    private boolean update(Criteria which, Update change) {
        return mongoTemplate.updateFirst(new Query(which), change, Review.class).getMatchedCount() == 1;
    }

    private Criteria flagged() {
        return Criteria.where("needsCheck").is(true).and("removed").is(false);
    }

    private Criteria filters(ReviewSearchRequest request) {
        Criteria criteria = Criteria.where("type").is(request.type())
                .and("targetId").is(request.target()).and("removed").is(false);
        if (request.stars() != null) {
            criteria = criteria.and("rating").is(request.stars());
        }
        if (request.withPhotos()) {
            criteria = criteria.and("photoIds.0").exists(true);
        }
        return criteria;
    }
}
