package com.makemytrip.demo.services;

import com.makemytrip.demo.dto.LoginRequest;
import com.makemytrip.demo.dto.LoginResponse;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.ProfileRequest;
import com.makemytrip.demo.dto.SignupRequest;
import com.makemytrip.demo.dto.UserResponse;
import com.makemytrip.demo.dto.UserSearchRequest;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.repositaries.UserSearchRepositary;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class UserServices {

    private static final String DEFAULT_ROLE = "USER";
    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";
    private static final String DUPLICATE_EMAIL_MESSAGE = "An account with this email already exists";

    private final UserRepositary userRepositary;
    private final UserSearchRepositary userSearch;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserServices(
            UserRepositary userRepositary,
            UserSearchRepositary userSearch,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepositary = userRepositary;
        this.userSearch = userSearch;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public UserResponse signup(SignupRequest request) {
        // BCrypt only accepts 72 bytes, and special characters use more than one byte each.
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long");
        }

        String normalizedEmail = normalizeEmail(request.email());

        if (userRepositary.findFirstByEmailIgnoreCase(normalizedEmail) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, DUPLICATE_EMAIL_MESSAGE);
        }

        Users user = new Users();
        user.setFirstname(request.firstname().trim());
        user.setLastname(request.lastname() != null ? request.lastname().trim() : null);
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(DEFAULT_ROLE);
        user.setPhoneNumber(request.phoneNumber() != null ? request.phoneNumber().trim() : null);

        try {
            Users saved = userRepositary.save(user);
            return UserResponse.from(saved);
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, DUPLICATE_EMAIL_MESSAGE);
        }
    }

    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        Users user = userRepositary.findFirstByEmailIgnoreCase(normalizedEmail);

        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS_MESSAGE);
        }

        String token = jwtService.generateToken(user);
        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                UserResponse.from(user)
        );
    }

    public UserResponse getCurrentUser(String userId) {
        Users user = userRepositary.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return UserResponse.from(user);
    }

    public UserResponse updateProfile(String userId, ProfileRequest request) {
        return userSearch.updateProfile(userId, request.firstname().trim(), blankToNull(request.lastname()),
                        blankToNull(request.phoneNumber()))
                .map(UserResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public PageResponse<UserResponse> search(UserSearchRequest request) {
        return PageResponse.of(userSearch.search(request).stream().map(UserResponse::from).toList(),
                request.page(), request.size(), userSearch.count(request));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
