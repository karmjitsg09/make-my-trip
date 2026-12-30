package com.makemytrip.demo.dto;

import java.util.List;

// stars holds the number of 1, 2, 3, 4 and 5 star reviews, in that order.
public record ReviewSummary(String targetId, double average, long count, List<Long> stars, long demoCount) {
}
