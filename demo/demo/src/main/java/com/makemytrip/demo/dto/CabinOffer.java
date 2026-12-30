package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.Cabin;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.PriceLine;
import com.makemytrip.demo.models.PriceQuote;

import java.math.BigDecimal;
import java.util.List;

// price is what a seat costs now. standardPrice is the price the admin set.
public record CabinOffer(
        CabinType type,
        BigDecimal price,
        BigDecimal standardPrice,
        List<PriceLine> adjustments,
        int totalSeats,
        int availableSeats
) {
    public static CabinOffer from(Cabin cabin, PriceQuote quote) {
        return new CabinOffer(cabin.getType(), quote.price(), quote.getStandardPrice(), quote.getAdjustments(),
                cabin.getTotalSeats(), cabin.getAvailableSeats());
    }
}
