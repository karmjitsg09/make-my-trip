package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

// The user's id is the document's id, so each user has one set of preferences.
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "TravelPreferences")
public class TravelPreferences {
    @Id
    private String userId;
    private String seatPosition;
    private CabinType cabinType;
    private String roomTypeName;
}
