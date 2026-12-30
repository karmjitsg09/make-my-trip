package com.makemytrip.demo.config;

import com.makemytrip.demo.models.Flight;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.Review;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

// Runs only when DEMO_DATA=true. It adds what is missing and never changes or deletes anything.
@Component
@Order(2)
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    private static final int DAYS = 45;

    private final MongoTemplate mongoTemplate;

    public DemoDataLoader(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            LocalDate tomorrow = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
            List<Flight> flights = DemoCatalog.flights(tomorrow, DAYS);
            Set<String> savedFlights = mongoTemplate.find(
                            Query.query(Criteria.where("departureTime").gte(flights.get(0).getDepartureTime()
                                    .minusSeconds(86400))), Flight.class)
                    .stream().map(this::key).collect(Collectors.toSet());
            List<Flight> newFlights = flights.stream().filter(f -> !savedFlights.contains(key(f))).toList();

            Set<String> savedHotels = mongoTemplate.findAll(Hotel.class).stream()
                    .map(this::key).collect(Collectors.toSet());
            List<Hotel> newHotels = DemoCatalog.hotels().stream().filter(h -> !savedHotels.contains(key(h))).toList();

            if (!newFlights.isEmpty()) {
                mongoTemplate.insertAll(newFlights);
            }
            if (!newHotels.isEmpty()) {
                mongoTemplate.insertAll(newHotels);
            }
            log.info("Demo data: added {} flights and {} hotels", newFlights.size(), newHotels.size());
            addDemoReviews(flights);
        } catch (DataAccessException ex) {
            log.error("Could not add the demo data. Check the database connection.", ex);
        }
    }

    // Added once. Only the hotels from DemoCatalog get them, never a hotel an admin added.
    private void addDemoReviews(List<Flight> flights) {
        if (mongoTemplate.exists(Query.query(Criteria.where("demo").is(true)), Review.class)) {
            return;
        }
        Set<String> demoHotels = DemoCatalog.hotels().stream().map(this::key).collect(Collectors.toSet());
        List<Hotel> hotels = mongoTemplate.findAll(Hotel.class).stream()
                .filter(h -> demoHotels.contains(key(h))).toList();
        Instant now = Instant.now();
        List<Review> reviews = new ArrayList<>(DemoReviews.forHotels(hotels, now));
        Map<String, String> airlines = new TreeMap<>();
        flights.forEach(f -> airlines.put(f.getFlightNumber(), f.getAirline()));
        for (int i = 0; i < 3; i++) {
            for (Map.Entry<String, String> flight : airlines.entrySet()) {
                reviews.add(DemoReviews.forFlight(i + flight.getKey().hashCode() % 4 + 4, flight.getKey(),
                        flight.getValue(), now));
            }
        }
        mongoTemplate.insertAll(reviews);
        log.info("Demo data: added {} reviews", reviews.size());
    }

    private String key(Flight flight) {
        return flight.getFlightNumber() + "|" + flight.getDepartureTime();
    }

    private String key(Hotel hotel) {
        return hotel.getCityKey() + "|" + hotel.getName();
    }
}
