package com.makemytrip.demo.services;

import java.util.List;
import java.util.Optional;
import java.util.Set;

// The cities we suggest and what they are known for. Add a line here for a new city.
public final class Destinations {

    // airport is null when the city has no flights on this site.
    public record Destination(String city, String airport, String text, Set<String> tags) {
    }

    public static final List<Destination> ALL = List.of(
            new Destination("Goa", "GOI", "Sandy beaches and fresh seafood", Set.of("beaches", "good food")),
            new Destination("Chennai", "MAA", "A long beach and old temples", Set.of("beaches", "history")),
            new Destination("Mumbai", "BOM", "The sea front, films and busy markets", Set.of("big cities", "good food")),
            new Destination("Delhi", "DEL", "Forts, monuments and street food", Set.of("big cities", "history")),
            new Destination("Bengaluru", "BLR", "Gardens, cafes and mild weather", Set.of("big cities", "gardens")),
            new Destination("Hyderabad", "HYD", "Charminar and biryani", Set.of("history", "good food")),
            new Destination("Kolkata", "CCU", "Old houses, books and sweets", Set.of("history", "culture")),
            new Destination("Manali", null, "Snow, pine forests and quiet roads", Set.of("mountains"))
    );

    private Destinations() {
    }

    public static Optional<Destination> byCity(String city) {
        return ALL.stream().filter(d -> d.city().equalsIgnoreCase(city)).findFirst();
    }

    public static Optional<Destination> byAirport(String code) {
        return ALL.stream().filter(d -> code != null && code.equals(d.airport())).findFirst();
    }

    static Set<String> tags(String city) {
        return byCity(city).map(Destination::tags).orElse(Set.of());
    }
}
