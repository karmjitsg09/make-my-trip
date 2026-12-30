package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.util.List;

// The price of one seat, or of one room for the whole stay, before taxes.
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PriceQuote {
    // For one seat, or for one room for one night
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal standardPrice;

    // Always 1 for flights.
    private int nights;

    // Why the price is higher than usual, and by how much
    private List<PriceLine> adjustments = List.of();

    public BigDecimal price() {
        return adjustments.stream().map(PriceLine::getAmount)
                .reduce(standardPrice.multiply(BigDecimal.valueOf(nights)), BigDecimal::add);
    }
}
