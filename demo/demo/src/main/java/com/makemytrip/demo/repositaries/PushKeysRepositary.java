package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.models.PushKeys;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PushKeysRepositary extends MongoRepository<PushKeys, String> {
}
