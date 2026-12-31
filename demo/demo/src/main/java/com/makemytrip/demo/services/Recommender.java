package com.makemytrip.demo.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// Gives every hotel and city a score for one traveller. Four things count:
//   1. places like the ones they went to (more if they gave a good review, less after a bad one)
//   2. what travellers with the same trips also chose ("collaborative filtering")
//   3. places like the ones they saved with the heart
//   4. what they marked as helpful or not helpful
//   5. the guest rating
// Every new trip, review, heart or click changes the next result.
public final class Recommender {

    // hotelId is null for a flight. rating is 0 when there is no review.
    public record Visit(String userId, String city, String hotelId, int rating) {
    }

    // type is HOTEL or DESTINATION. The id of a destination is its city.
    record Candidate(String type, String id, String city, double rating, long reviews) {
    }

    record Feedback(String type, String id, String city, boolean helpful) {
    }

    // what is for example "Sea View in Goa" or "a flight to Goa". hotelId is null for a flight.
    record Saved(String what, String city, String hotelId) {
    }

    record Suggestion(Candidate candidate, double score, String headline, List<String> why) {
    }

    private record Similar(int travellers, double score, boolean sample) {
    }

    private Recommender() {
    }

    static List<Suggestion> suggest(List<Visit> mine, List<Visit> others, List<Feedback> feedback,
                                    List<Saved> saved, List<Candidate> candidates) {
        Map<String, Double> tripTaste = new HashMap<>();
        mine.forEach(visit -> addTaste(tripTaste, visit.city(), weight(visit.rating())));
        Map<String, Double> clickTaste = new HashMap<>();
        feedback.forEach(f -> addTaste(clickTaste, f.city(), f.helpful() ? 1 : -0.5));

        Map<String, Double> savedTaste = new HashMap<>();
        saved.forEach(item -> addTaste(savedTaste, item.city(), 1));

        List<Suggestion> result = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (!alreadyKnown(candidate, mine, feedback, saved)) {
                result.add(rate(candidate, mine, others, saved, tripTaste, clickTaste, savedTaste));
            }
        }
        result.sort(Comparator.comparingDouble(Suggestion::score).reversed());
        return result;
    }

    private static Suggestion rate(Candidate c, List<Visit> mine, List<Visit> others, List<Saved> saved,
                                   Map<String, Double> tripTaste, Map<String, Double> clickTaste,
                                   Map<String, Double> savedTaste) {
        double trips = match(tripTaste, c.city());
        double clicks = match(clickTaste, c.city());
        double wishes = match(savedTaste, c.city());
        Similar similar = similarTravellers(c, mine, others);
        double rating = c.reviews() == 0 ? 0.6 : c.rating() / 5;
        double score = 2 * trips + 1.5 * wishes + clicks + similar.score() + rating;

        List<String> why = new ArrayList<>();
        String headline = null;
        String sharedTag = trips > 0 ? bestTag(tripTaste, c.city()) : null;
        if (sharedTag != null) {
            String place = mine.stream().filter(v -> weight(v.rating()) > 0)
                    .map(Visit::city).filter(city -> Destinations.tags(city).contains(sharedTag)).findFirst().orElse("a similar place");
            headline = "You liked " + sharedTag + "! Try " + c.city() + ".";
            why.add(place.equals(c.city()) ? "One of your trips is to " + place + "."
                    : "One of your trips is to " + place + ". " + c.city() + " is also known for " + sharedTag + ".");
        }
        if (wishes > 0) {
            String tag = bestTag(savedTaste, c.city());
            Saved like = saved.stream().filter(item -> item.city().equals(c.city())).findFirst()
                    .or(() -> saved.stream().filter(item -> Destinations.tags(item.city()).contains(tag)).findFirst())
                    .orElseThrow();
            why.add("You saved " + like.what() + ". " + (like.city().equals(c.city()) ? "This is in the same city."
                    : c.city() + " is also known for " + tag + "."));
            headline = headline == null ? "Because you saved " + like.what() + "." : headline;
        }
        if (similar.travellers() > 0) {
            String text = (similar.travellers() == 1 ? "1 traveller who shares" : similar.travellers() + " travellers who share")
                    + " a trip with you also chose this";
            why.add(text + (similar.sample() ? " (sample data)." : "."));
            headline = headline == null ? "Travellers like you chose this." : headline;
        }
        if (clicks > 0) {
            why.add("You marked something similar as helpful.");
            headline = headline == null ? "Similar to what you found helpful." : headline;
        }
        if (c.reviews() > 0) {
            String text = "Guests rate it " + String.format(Locale.ROOT, "%.1f", c.rating()) + " out of 5.";
            why.add(text);
            headline = headline == null ? text : headline;
        }
        if (why.isEmpty()) {
            why.add("You have not been here yet.");
            headline = "Somewhere new for you.";
        }
        return new Suggestion(c, score, headline, why);
    }

    // A good review counts double. After a bad review, similar places move down.
    private static double weight(int rating) {
        return rating == 0 || rating == 3 ? 1 : rating > 3 ? 2 : -2;
    }

    private static void addTaste(Map<String, Double> taste, String city, double weight) {
        Destinations.tags(city).forEach(tag -> taste.merge(tag, weight, Double::sum));
    }

    // From -1 to 1, so one long travel history does not hide everything else
    private static double match(Map<String, Double> taste, String city) {
        Set<String> tags = Destinations.tags(city);
        double best = Math.max(1, taste.values().stream().mapToDouble(Math::abs).max().orElse(1));
        double sum = tags.stream().mapToDouble(tag -> taste.getOrDefault(tag, 0.0)).sum();
        return tags.isEmpty() ? 0 : sum / tags.size() / best;
    }

    private static String bestTag(Map<String, Double> taste, String city) {
        return Destinations.tags(city).stream().filter(tag -> taste.getOrDefault(tag, 0.0) > 0)
                .max(Comparator.<String>comparingDouble(taste::get).thenComparing(Comparator.reverseOrder())).orElse(null);
    }

    // The more trips two people share, the more the other person's choices count.
    private static Similar similarTravellers(Candidate candidate, List<Visit> mine, List<Visit> others) {
        Set<String> myCities = new HashSet<>();
        mine.forEach(visit -> myCities.add(visit.city()));
        Map<String, Set<String>> citiesOf = new HashMap<>();
        Set<String> choseIt = new HashSet<>();
        for (Visit visit : others) {
            citiesOf.computeIfAbsent(visit.userId(), id -> new HashSet<>()).add(visit.city());
            boolean same = candidate.type().equals("HOTEL") ? candidate.id().equals(visit.hotelId())
                    : candidate.city().equals(visit.city());
            if (same && weight(visit.rating()) > 0) {
                choseIt.add(visit.userId());
            }
        }
        int travellers = 0;
        double points = 0;
        boolean sample = false;
        for (String person : choseIt) {
            Set<String> shared = new HashSet<>(citiesOf.get(person));
            shared.retainAll(myCities);
            shared.remove(candidate.city());
            if (!shared.isEmpty()) {
                travellers++;
                points += (double) shared.size() / myCities.size();
                sample |= person.startsWith("demo-");
            }
        }
        return new Similar(travellers, Math.min(1.5, Math.log1p(points)), sample);
    }

    private static boolean alreadyKnown(Candidate c, List<Visit> mine, List<Feedback> feedback, List<Saved> saved) {
        boolean visited = mine.stream().anyMatch(v ->
                c.type().equals("HOTEL") ? c.id().equals(v.hotelId()) : c.city().equals(v.city()));
        boolean unwanted = feedback.stream().anyMatch(f ->
                !f.helpful() && f.type().equals(c.type()) && f.id().equals(c.id()));
        boolean onTheList = saved.stream().anyMatch(item -> c.type().equals("HOTEL")
                ? c.id().equals(item.hotelId()) : item.hotelId() == null && c.city().equals(item.city()));
        return visited || unwanted || onTheList;
    }
}
