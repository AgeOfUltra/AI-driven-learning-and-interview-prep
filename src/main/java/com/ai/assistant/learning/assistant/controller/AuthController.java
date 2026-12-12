package com.ai.assistant.learning.assistant.controller;


import com.ai.assistant.learning.assistant.auth.AuthCookies;
import com.ai.assistant.learning.assistant.auth.LoginRequest;
import com.ai.assistant.learning.assistant.auth.SignupRequest;
import com.ai.assistant.learning.assistant.common.ApiException;
import com.ai.assistant.learning.assistant.dto.UserResponse;
import com.ai.assistant.learning.assistant.repo.UserRepository;
import com.ai.assistant.learning.assistant.service.UserService;
import com.ai.assistant.learning.assistant.user.User;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserService users;
    private final UserRepository repo;
    private final AuthCookies cookies;

    /** Saves the user. The frontend then navigates to /login. */
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    UserResponse signup(@Valid @RequestBody SignupRequest r) {
        return UserResponse.from(users.signup(r));
    }

    /** Verifies email + password, then issues the JWT cookie. The frontend then navigates to /dashboard. */
    @PostMapping("/login")
    UserResponse login(@Valid @RequestBody LoginRequest r, HttpServletResponse res) {
        User u = users.authenticate(r);
        cookies.add(res, u);
        return UserResponse.from(u);
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(HttpServletResponse res) {
        cookies.clear(res);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    UserResponse me(Authentication auth) {
        return repo.findById(UUID.fromString(auth.getName()))
                .map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "NO_USER", "User not found"));
    }
}
