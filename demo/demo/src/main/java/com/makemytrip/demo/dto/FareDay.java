package com.makemytrip.demo.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// One day in the fare calendar. price is null when no flight has enough seats that day.
// note says why every flight costs more on that date, for example a holiday.
public record FareDay(LocalDate date, BigDecimal price, String note) {
}
