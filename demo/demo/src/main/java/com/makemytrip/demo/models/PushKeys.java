package com.makemytrip.demo.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

// Our own key pair for notifications. There is one, made the first time it is needed. privateKey never leaves the backend.
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "PushKeys")
public class PushKeys {
    @Id
    private String id;
    private String publicKey;
    private String privateKey;
}
