package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.Hotel;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface HotelRepositary extends MongoRepository<Hotel, String> {
    List<Hotel> findByActiveTrue();
}
