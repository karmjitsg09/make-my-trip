package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

// Photos live in the database, so they are still there after the app is deployed again.
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "ReviewPhotos")
public class ReviewPhoto {
    @Id
    private String id;
    private String reviewId;
    private byte[] data;
}
