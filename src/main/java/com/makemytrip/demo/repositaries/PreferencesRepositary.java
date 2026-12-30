package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.TravelPreferences;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PreferencesRepositary extends MongoRepository<TravelPreferences, String> {
}
