package com.makemytrip.demo.dto;

import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.models.TravelPreferences;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Used both to read and to save. An empty field means "no preference".
public record PreferencesForm(
        @Pattern(regexp = "WINDOW|MIDDLE|AISLE", message = "Choose window, middle or aisle")
        String seatPosition,

        CabinType cabinType,

        @Size(max = 60, message = "Room name is too long")
        String roomTypeName
) {
    public static PreferencesForm from(TravelPreferences p) {
        return new PreferencesForm(p.getSeatPosition(), p.getCabinType(), p.getRoomTypeName());
    }
}
