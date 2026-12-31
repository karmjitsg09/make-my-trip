package com.makemytrip.demo.services;

import com.makemytrip.demo.services.Recommender.Candidate;
import com.makemytrip.demo.services.Recommender.Feedback;
import com.makemytrip.demo.services.Recommender.Saved;
import com.makemytrip.demo.services.Recommender.Suggestion;
import com.makemytrip.demo.services.Recommender.Visit;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RecommenderTests {

    private static final Candidate GOA_HOTEL = hotel("g1", "Goa", 4.0);
    private static final Candidate CHENNAI_HOTEL = hotel("c1", "Chennai", 4.0);
    private static final Candidate DELHI_HOTEL = hotel("d1", "Delhi", 4.0);
    private static final Candidate MANALI_HOTEL = hotel("m1", "Manali", 4.0);
    private static final List<Candidate> ALL = List.of(DELHI_HOTEL, MANALI_HOTEL, CHENNAI_HOTEL, GOA_HOTEL);

    @Test
    void someoneWhoLikedABeachSeesOtherBeachesFirst() {
        List<Suggestion> result = Recommender.suggest(List.of(new Visit("me", "Goa", "g1", 5)), List.of(), List.of(), List.of(), ALL);
        assertThat(result.get(0).candidate()).isEqualTo(CHENNAI_HOTEL);
        assertThat(result.get(0).headline()).isEqualTo("You liked beaches! Try Chennai.");
        assertThat(result.get(0).why()).contains("One of your trips is to Goa. Chennai is also known for beaches.");
    }

    @Test
    void placesAlreadyVisitedAreNotSuggested() {
        List<Suggestion> result = Recommender.suggest(List.of(new Visit("me", "Goa", "g1", 5)), List.of(), List.of(), List.of(), ALL);
        assertThat(result).extracting(Suggestion::candidate).doesNotContain(GOA_HOTEL);
        Candidate goa = new Candidate("DESTINATION", "Goa", "Goa", 0, 0);
        assertThat(Recommender.suggest(List.of(new Visit("me", "Goa", null, 0)), List.of(), List.of(), List.of(), List.of(goa))).isEmpty();
    }

    @Test
    void aBadTripPushesSimilarPlacesDown() {
        List<Suggestion> result = Recommender.suggest(List.of(new Visit("me", "Goa", "g1", 1)), List.of(), List.of(), List.of(), ALL);
        assertThat(result.get(result.size() - 1).candidate()).isEqualTo(CHENNAI_HOTEL);
    }

    // Collaborative filtering: people who went to the same places as you also chose this.
    @Test
    void similarTravellersCount() {
        List<Visit> mine = List.of(new Visit("me", "Mumbai", null, 0));
        List<Visit> others = List.of(
                new Visit("a", "Mumbai", null, 0), new Visit("a", "Manali", "m1", 0),
                new Visit("b", "Mumbai", null, 0), new Visit("b", "Manali", "m1", 0),
                new Visit("c", "Kolkata", null, 0), new Visit("c", "Delhi", "d1", 0));
        List<Suggestion> result = Recommender.suggest(mine, others, List.of(), List.of(), List.of(DELHI_HOTEL, MANALI_HOTEL));
        assertThat(result.get(0).candidate()).isEqualTo(MANALI_HOTEL);
        assertThat(result.get(0).why()).contains("2 travellers who share a trip with you also chose this.");
        assertThat(String.join(" ", result.get(1).why())).doesNotContain("share");
    }

    @Test
    void sampleTravellersAreLabelled() {
        List<Suggestion> result = Recommender.suggest(List.of(new Visit("me", "Mumbai", null, 0)),
                List.of(new Visit("demo-Meera", "Mumbai", "x", 5), new Visit("demo-Meera", "Manali", "m1", 5)),
                List.of(), List.of(), List.of(MANALI_HOTEL));
        assertThat(result.get(0).why())
                .contains("1 traveller who shares a trip with you also chose this (sample data).");
    }

    @Test
    void feedbackChangesTheNextSuggestions() {
        List<Suggestion> before = Recommender.suggest(List.of(), List.of(), List.of(), List.of(), List.of(DELHI_HOTEL, MANALI_HOTEL, CHENNAI_HOTEL));
        assertThat(before).hasSize(3);

        List<Suggestion> after = Recommender.suggest(List.of(), List.of(),
                List.of(new Feedback("HOTEL", "d1", "Delhi", false), new Feedback("DESTINATION", "Goa", "Goa", true)),
                List.of(), List.of(DELHI_HOTEL, MANALI_HOTEL, CHENNAI_HOTEL));
        assertThat(after).extracting(Suggestion::candidate).containsExactly(CHENNAI_HOTEL, MANALI_HOTEL);
        assertThat(after.get(0).why()).contains("You marked something similar as helpful.");
    }

    @Test
    void aNewUserSeesWellRatedPlacesWithAnHonestReason() {
        List<Suggestion> result = Recommender.suggest(List.of(), List.of(), List.of(), List.of(),
                List.of(hotel("d1", "Delhi", 3.1), hotel("m1", "Manali", 4.8)));
        assertThat(result.get(0).candidate().id()).isEqualTo("m1");
        assertThat(result.get(0).headline()).isEqualTo("Guests rate it 4.8 out of 5.");
        assertThat(result.get(0).why()).isNotEmpty();
    }

    // Someone without any trips still gets personal suggestions from the places they saved.
    @Test
    void savedPlacesGiveSimilarSuggestions() {
        List<Suggestion> result = Recommender.suggest(List.of(), List.of(), List.of(),
                List.of(new Saved("Goa Hotel in Goa", "Goa", "g1")), ALL);
        assertThat(result.get(0).candidate()).isEqualTo(CHENNAI_HOTEL);
        assertThat(result.get(0).headline()).isEqualTo("Because you saved Goa Hotel in Goa.");
        assertThat(result.get(0).why()).contains("You saved Goa Hotel in Goa. Chennai is also known for beaches.");
        assertThat(result).extracting(Suggestion::candidate).doesNotContain(GOA_HOTEL);
    }

    @Test
    void aSavedFlightSuggestsHotelsInThatCity() {
        Candidate goa = new Candidate("DESTINATION", "Goa", "Goa", 0, 0);
        List<Suggestion> result = Recommender.suggest(List.of(), List.of(), List.of(),
                List.of(new Saved("a flight to Goa", "Goa", null)), List.of(DELHI_HOTEL, GOA_HOTEL, goa));
        assertThat(result.get(0).candidate()).isEqualTo(GOA_HOTEL);
        assertThat(result.get(0).why()).contains("You saved a flight to Goa. This is in the same city.");
        assertThat(result).extracting(Suggestion::candidate).doesNotContain(goa);
    }

    private static Candidate hotel(String id, String city, double rating) {
        return new Candidate("HOTEL", id, city, rating, 5);
    }
}
