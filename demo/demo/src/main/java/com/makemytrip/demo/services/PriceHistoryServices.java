package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.PriceHistoryResponse;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.PriceChange;
import com.makemytrip.demo.repositaries.PriceHistoryRepositary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Service
public class PriceHistoryServices {

    private static final Logger log = LoggerFactory.getLogger(PriceHistoryServices.class);
    private static final int[] SAMPLE_PERCENTS = {0, 10, 25};

    private final PriceHistoryRepositary priceHistory;
    private final boolean demoData;

    public PriceHistoryServices(PriceHistoryRepositary priceHistory,
                                @Value("${app.demo-data.enabled:false}") boolean demoData) {
        this.priceHistory = priceHistory;
        this.demoData = demoData;
    }

    static String flightItem(String flightId, CabinType cabin) {
        return "FLIGHT|" + flightId + "|" + cabin;
    }

    static String roomItem(String hotelId, String roomKey, String night) {
        return "HOTEL|" + hotelId + "|" + roomKey + "|" + night;
    }

    // Saves nothing when the price stayed the same.
    public void record(String item, BigDecimal oldPrice, BigDecimal newPrice, String reason) {
        if (oldPrice.compareTo(newPrice) == 0) {
            return;
        }
        PriceChange change = new PriceChange();
        change.setItem(item);
        change.setOldPrice(oldPrice);
        change.setNewPrice(newPrice);
        change.setReason(reason);
        change.setAt(Instant.now());
        try {
            priceHistory.save(change);
        } catch (RuntimeException ex) {
            // The graph misses one step. The booking itself must not fail because of that.
            log.warn("Could not save a price change of {}: {}", item, ex.getMessage());
        }
    }

    public PriceHistoryResponse history(String item, BigDecimal standardPrice, BigDecimal currentPrice) {
        List<PriceHistoryResponse.Change> real = priceHistory.find(item).stream()
                .map(PriceHistoryResponse.Change::from).toList();
        List<PriceHistoryResponse.Change> changes = new ArrayList<>();
        if (demoData) {
            Instant end = real.isEmpty() ? Instant.now() : real.get(0).at();
            changes.addAll(sample(item, standardPrice, real.isEmpty() ? currentPrice : real.get(0).oldPrice(), end));
        }
        changes.addAll(real);
        return new PriceHistoryResponse(currentPrice, changes);
    }

    // Made-up history for the demo flights and hotels, always marked as a sample.
    // The same item always gives the same history. It ends at the price where the real history starts.
    private List<PriceHistoryResponse.Change> sample(String item, BigDecimal standard, BigDecimal last, Instant end) {
        Random random = new Random(item.hashCode());
        List<BigDecimal> prices = new ArrayList<>();
        BigDecimal previous = null;
        for (int i = 0; i < 5; i++) {
            BigDecimal price = standard.multiply(BigDecimal.valueOf(100 + SAMPLE_PERCENTS[random.nextInt(3)]))
                    .movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
            if (previous == null || price.compareTo(previous) != 0) {
                prices.add(price);
            }
            previous = price;
        }
        if (previous.compareTo(last) != 0) {
            prices.add(last);
        }
        if (prices.size() == 1) {
            prices.add(0, standard.multiply(new BigDecimal("1.10")).setScale(2, RoundingMode.HALF_UP));
        }
        List<PriceHistoryResponse.Change> changes = new ArrayList<>();
        for (int i = 1; i < prices.size(); i++) {
            Instant at = end.minus(Duration.ofDays(4L * (prices.size() - i)));
            changes.add(new PriceHistoryResponse.Change(prices.get(i - 1), prices.get(i), "Sample change", at, true));
        }
        return changes;
    }
}
