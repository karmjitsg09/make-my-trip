package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.Booking;
import com.makemytrip.demo.models.BookingStatus;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.Review;
import com.makemytrip.demo.services.Destinations;
import com.makemytrip.demo.services.Recommender.Visit;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// Turns paid bookings and hotel reviews into "this person was in this place".
@Repository
public class VisitRepositary {

    // Enough for good suggestions, and the page stays fast with many users.
    private static final int MOST_ROWS = 2000;

    private final MongoTemplate mongoTemplate;

    public VisitRepositary(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public List<Visit> of(String userId) {
        return toVisits(bookings(Criteria.where("userId").is(userId)), reviews(Criteria.where("userId").is(userId)));
    }

    // The trips of other people who went to at least one of these cities
    public List<Visit> ofOthers(String userId, Collection<String> cities) {
        List<String> airports = cities.stream().flatMap(c -> Destinations.byCity(c).stream())
                .map(Destinations.Destination::airport).filter(Objects::nonNull).toList();
        Query sameCities = new Query(paid(Criteria.where("userId").ne(userId)).orOperator(
                Criteria.where("city").in(cities), Criteria.where("toCode").in(airports))).limit(MOST_ROWS);
        List<String> people = mongoTemplate.findDistinct(sameCities, "userId", Booking.class, String.class);
        return toVisits(people.isEmpty() ? List.of() : bookings(Criteria.where("userId").in(people)),
                reviews(Criteria.where("userId").ne(userId)));
    }

    // Where this person usually flies from. Null when they have not flown yet.
    public String homeAirport(String userId) {
        Map<String, Integer> count = new HashMap<>();
        bookings(Criteria.where("userId").is(userId).and("type").is(BookingType.FLIGHT))
                .forEach(b -> count.merge(b.getFromCode(), 1, Integer::sum));
        return count.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    private List<Booking> bookings(Criteria who) {
        Query query = new Query(paid(who)).with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(MOST_ROWS);
        query.fields().include("userId", "type", "fromCode", "toCode", "city", "hotelId");
        return mongoTemplate.find(query, Booking.class);
    }

    private Criteria paid(Criteria who) {
        return who.and("status").in(BookingStatus.CONFIRMED, BookingStatus.COMPLETED);
    }

    private List<Review> reviews(Criteria who) {
        Query query = new Query(who.and("type").is(BookingType.HOTEL).and("removed").is(false))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(MOST_ROWS);
        query.fields().include("userId", "targetId", "rating");
        return mongoTemplate.find(query, Review.class);
    }

    private List<Visit> toVisits(List<Booking> bookings, List<Review> reviews) {
        Map<String, Integer> ratings = new HashMap<>();
        reviews.forEach(r -> ratings.put(r.getUserId() + "|" + r.getTargetId(), r.getRating()));
        List<Visit> visits = new ArrayList<>();
        for (Booking b : bookings) {
            if (b.getType() == BookingType.HOTEL) {
                Integer rating = ratings.remove(b.getUserId() + "|" + b.getHotelId());
                visits.add(new Visit(b.getUserId(), b.getCity(), b.getHotelId(), rating == null ? 0 : rating));
            } else {
                Destinations.byAirport(b.getToCode())
                        .ifPresent(d -> visits.add(new Visit(b.getUserId(), d.city(), null, 0)));
            }
        }
        // Reviews without a booking here are the demo reviews.
        Map<String, String> cities = cities();
        reviews.stream().filter(r -> ratings.containsKey(r.getUserId() + "|" + r.getTargetId()))
                .filter(r -> cities.containsKey(r.getTargetId()))
                .forEach(r -> visits.add(new Visit(r.getUserId(), cities.get(r.getTargetId()), r.getTargetId(), r.getRating())));
        return visits;
    }

    private Map<String, String> cities() {
        Query query = new Query();
        query.fields().include("city");
        Map<String, String> cities = new HashMap<>();
        mongoTemplate.find(query, Hotel.class).forEach(h -> cities.put(h.getId(), h.getCity()));
        return cities;
    }
}
