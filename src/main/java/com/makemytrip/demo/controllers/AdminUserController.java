package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.UserResponse;
import com.makemytrip.demo.dto.UserSearchRequest;
import com.makemytrip.demo.services.UserServices;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Only admins reach this: see "/admin/**" in SecurityConfig.
@RestController
@RequestMapping("/admin/users")
public class AdminUserController {

    private final UserServices userServices;

    public AdminUserController(UserServices userServices) {
        this.userServices = userServices;
    }

    @GetMapping
    public PageResponse<UserResponse> search(@Valid @ModelAttribute UserSearchRequest request) {
        return userServices.search(request);
    }
}
