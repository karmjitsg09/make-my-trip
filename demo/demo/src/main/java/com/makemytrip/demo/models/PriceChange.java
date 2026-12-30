package com.makemytrip.demo.models;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

// Saved each time a price goes up or down. The price graph is drawn from these.
@Data
@NoArgsConstructor
@Document(collection = "PriceChanges")
public class PriceChange {
    @Id
    private String id;

    // "FLIGHT|flight id|cabin" or "HOTEL|hotel id|room|night"
    private String item;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal oldPrice;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal newPrice;
    private String reason;
    private Instant at;
}
