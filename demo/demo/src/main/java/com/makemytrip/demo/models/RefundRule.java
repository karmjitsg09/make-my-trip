package com.makemytrip.demo.models;

// Every refund rule with its percent. services/RefundRules.java decides which one applies.
public enum RefundRule {
    FLIGHT_CANCELLED(100, "The airline cancelled the flight"),
    WITHIN_24_HOURS(50, "Cancelled within 24 hours of booking"),
    EARLY(25, "Cancelled later, 3 days or more before the trip"),
    LATE(0, "Cancelled later, less than 3 days before the trip"),
    NOT_PAID(0, "Cancelled before paying, so there is nothing to refund");

    private final int percent;
    private final String text;

    RefundRule(int percent, String text) {
        this.percent = percent;
        this.text = text;
    }

    public int getPercent() {
        return percent;
    }

    public String getText() {
        return text;
    }
}
