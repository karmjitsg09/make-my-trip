package com.makemytrip.demo.repositaries;

import com.makemytrip.demo.dto.UserSearchRequest;
import com.makemytrip.demo.models.Users;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Repository
public class UserSearchRepositary {

    private final MongoTemplate mongoTemplate;

    public UserSearchRepositary(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public List<Users> search(UserSearchRequest request) {
        return mongoTemplate.find(new Query(filters(request))
                .with(PageRequest.of(request.page(), request.size(), Sort.by("firstname", "_id"))), Users.class);
    }

    public long count(UserSearchRequest request) {
        return mongoTemplate.count(new Query(filters(request)), Users.class);
    }

    // Changes only these three fields, so the password and the role are never touched.
    public Optional<Users> updateProfile(String userId, String firstname, String lastname, String phoneNumber) {
        Update update = new Update().set("firstname", firstname).set("lastname", lastname)
                .set("phoneNumber", phoneNumber);
        return Optional.ofNullable(mongoTemplate.findAndModify(new Query(Criteria.where("_id").is(userId)), update,
                FindAndModifyOptions.options().returnNew(true), Users.class));
    }

    static Criteria filters(UserSearchRequest request) {
        Criteria criteria = new Criteria();
        if (request.role() != null && !request.role().isEmpty()) {
            criteria = criteria.and("role").is(request.role());
        }
        if (request.search() != null && !request.search().isBlank()) {
            // Pattern.quote makes every character count as plain text.
            Pattern text = Pattern.compile(Pattern.quote(request.search().trim()), Pattern.CASE_INSENSITIVE);
            criteria = criteria.orOperator(Criteria.where("firstname").regex(text),
                    Criteria.where("lastname").regex(text), Criteria.where("email").regex(text));
        }
        return criteria;
    }
}
