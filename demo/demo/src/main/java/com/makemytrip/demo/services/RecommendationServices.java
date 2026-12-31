package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.RecommendationFeedbackRequest;
import com.makemytrip.demo.dto.RecommendationResponse;
import com.makemytrip.demo.dto.ReviewSummary;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.RecommendationFeedback;
import com.makemytrip.demo.models.SavedItem;
import com.makemytrip.demo.repositaries.HotelRepositary;
import com.makemytrip.demo.repositaries.RecommendationFeedbackRepositary;
import com.makemytrip.demo.repositaries.ReviewAtomicRepositary;
import com.makemytrip.demo.repositaries.SavedItemRepositary;
import com.makemytrip.demo.repositaries.VisitRepositary;
import com.makemytrip.demo.services.Destinations.Destination;
import com.makemytrip.demo.services.Recommender.Candidate;
import com.makemytrip.demo.services.Recommender.Feedback;
import com.makemytrip.demo.services.Recommender.Saved;
import com.makemytrip.demo.services.Recommender.Suggestion;
import com.makemytrip.demo.services.Recommender.Visit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

// Collects the data, lets Recommender choose, and adds names and pictures.
@Service
public class RecommendationServices {

    private static final String HOTEL = "HOTEL";
    private static final String DESTINATION = "DESTINATION";
    private static final int MOST_OF_ONE_TYPE = 3;

    private final HotelRepositary hotelRepositary;
    private final ReviewAtomicRepositary reviewAtomic;
    private final VisitRepositary visits;
    private final RecommendationFeedbackRepositary feedbackRepositary;
    private final SavedItemRepositary savedItems;

    public RecommendationServices(
            HotelRepositary hotelRepositary,
            ReviewAtomicRepositary reviewAtomic,
            VisitRepositary visits,
            RecommendationFeedbackRepositary feedbackRepositary,
            SavedItemRepositary savedItems
    ) {
        this.hotelRepositary = hotelRepositary;
        this.reviewAtomic = reviewAtomic;
        this.visits = visits;
        this.feedbackRepositary = feedbackRepositary;
        this.savedItems = savedItems;
    }

    public List<RecommendationResponse> suggest(String userId) {
        List<Visit> mine = visits.of(userId);
        Set<String> cities = mine.stream().map(Visit::city).collect(Collectors.toSet());
        List<Visit> others = cities.isEmpty() ? List.of() : visits.ofOthers(userId, cities);
        List<RecommendationFeedback> clicks = feedbackRepositary.findByUserId(userId);
        List<Feedback> feedback = clicks.stream()
                .map(f -> new Feedback(f.getType(), f.getTargetId(), f.getCity(), f.isHelpful())).toList();

        List<Saved> saved = savedItems.findByUserIdOrderBySavedAtDesc(userId).stream().map(this::toSaved).toList();

        Map<String, Hotel> hotels = hotelRepositary.findByActiveTrue().stream()
                .collect(Collectors.toMap(Hotel::getId, Function.identity()));
        List<Suggestion> best = Recommender.suggest(mine, others, feedback, saved, candidates(hotels));

        String home = visits.homeAirport(userId);
        Set<String> helpful = clicks.stream().filter(RecommendationFeedback::isHelpful)
                .map(f -> f.getType() + f.getTargetId()).collect(Collectors.toCollection(HashSet::new));
        List<RecommendationResponse> result = new ArrayList<>();
        int hotelCount = 0;
        int cityCount = 0;
        for (Suggestion s : best) {
            boolean marked = helpful.contains(s.candidate().type() + s.candidate().id());
            if (s.candidate().type().equals(HOTEL) && hotelCount < MOST_OF_ONE_TYPE) {
                hotelCount++;
                result.add(forHotel(hotels.get(s.candidate().id()), s, marked));
            } else if (s.candidate().type().equals(DESTINATION) && cityCount < MOST_OF_ONE_TYPE) {
                cityCount++;
                result.add(forCity(Destinations.byCity(s.candidate().city()).orElseThrow(), s, marked, home));
            }
        }
        return result;
    }

    public void saveFeedback(String userId, RecommendationFeedbackRequest request) {
        String city = request.type().equals(HOTEL)
                ? hotelRepositary.findById(request.id()).map(Hotel::getCity).orElseThrow(this::notFound)
                : Destinations.byCity(request.id()).map(Destination::city).orElseThrow(this::notFound);
        feedbackRepositary.save(new RecommendationFeedback(userId + "|" + request.type() + "|" + request.id(),
                userId, request.type(), request.id(), city, request.helpful()));
    }

    public void showHiddenAgain(String userId) {
        feedbackRepositary.deleteByUserIdAndHelpfulFalse(userId);
    }

    private Saved toSaved(SavedItem item) {
        return item.getType() == BookingType.HOTEL
                ? new Saved(item.getTitle() + " in " + item.getCity(), item.getCity(), item.getTargetId())
                : new Saved("a flight to " + item.getCity(), item.getCity(), null);
    }

    private List<Candidate> candidates(Map<String, Hotel> hotels) {
        Map<String, ReviewSummary> ratings = hotels.isEmpty() ? Map.of()
                : reviewAtomic.summaries(BookingType.HOTEL, hotels.keySet()).stream()
                .collect(Collectors.toMap(ReviewSummary::targetId, Function.identity()));
        List<Candidate> candidates = new ArrayList<>();
        for (Hotel hotel : hotels.values()) {
            ReviewSummary rating = ratings.get(hotel.getId());
            candidates.add(new Candidate(HOTEL, hotel.getId(), hotel.getCity(),
                    rating == null ? 0 : rating.average(), rating == null ? 0 : rating.count()));
        }
        Destinations.ALL.forEach(d -> candidates.add(new Candidate(DESTINATION, d.city(), d.city(), 0, 0)));
        return candidates;
    }

    private RecommendationResponse forHotel(Hotel hotel, Suggestion s, boolean marked) {
        return new RecommendationResponse(HOTEL, hotel.getId(), hotel.getName(), hotel.getCity(), hotel.getDescription(),
                hotel.getImages().isEmpty() ? null : hotel.getImages().get(0), null, null, s.headline(), s.why(), marked);
    }

    private RecommendationResponse forCity(Destination city, Suggestion s, boolean marked, String home) {
        boolean flies = city.airport() != null && !city.airport().equals(home);
        return new RecommendationResponse(DESTINATION, city.city(), city.city(), city.city(), city.text(), null,
                flies ? home : null, flies ? city.airport() : null, s.headline(), s.why(), marked);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Suggestion not found");
    }
}
