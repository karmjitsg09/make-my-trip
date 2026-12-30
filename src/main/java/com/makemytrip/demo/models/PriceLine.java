package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;

// One extra line on the bill, for example "Seats 21A, 22B".
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PriceLine {
    private String label;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal amount;
}
