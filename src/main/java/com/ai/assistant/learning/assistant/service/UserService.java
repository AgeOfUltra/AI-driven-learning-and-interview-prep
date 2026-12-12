package com.ai.assistant.learning.assistant.service;

import com.ai.assistant.learning.assistant.auth.LoginRequest;
import com.ai.assistant.learning.assistant.auth.SignupRequest;
import com.ai.assistant.learning.assistant.common.ApiException;
import com.ai.assistant.learning.assistant.repo.UserRepository;
import com.ai.assistant.learning.assistant.user.Role;
import com.ai.assistant.learning.assistant.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** All account-linking rules live here. */
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository repo;
    private final PasswordEncoder encoder;

    static final String GOOGLE_MSG =
            "This account uses Google sign-in. Sign in with Google, or reset your password to enable email login.";

    @Transactional
    public User signup(SignupRequest r) {
        String email = normalize(r.email());
        repo.findByEmail(email).ifPresent(existing -> {
            if (existing.getPasswordHash() == null)
                throw new ApiException(HttpStatus.CONFLICT, "GOOGLE_ACCOUNT", GOOGLE_MSG);
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email already registered");
        });

        User u = new User();
        u.setEmail(email);
        u.setName(r.name().trim());
        u.setPasswordHash(encoder.encode(r.password()));
        u.setRole(Role.VIEWER);              // never taken from the client
        return repo.save(u);
    }

    /** Checks email + password against the DB. The caller then issues the JWT. */
    @Transactional(readOnly = true)
    public User authenticate(LoginRequest r) {
        User u = repo.findByEmail(normalize(r.email()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Invalid email or password"));
        if (u.getPasswordHash() == null)
            throw new ApiException(HttpStatus.CONFLICT, "GOOGLE_ACCOUNT", GOOGLE_MSG);
        if (!encoder.matches(r.password(), u.getPasswordHash()))
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Invalid email or password");
        return u;
    }

    /** Google users are identified by the immutable `sub`, not by email. */
    @Transactional
    public User loginWithGoogle(String sub, String email, String name) {
        String e = normalize(email);
        return repo.findByGoogleSub(sub).orElseGet(() ->
                repo.findByEmail(e).map(existing -> {
                    existing.setGoogleSub(sub);
                    if (!existing.isEmailVerified()) {
                        existing.setPasswordHash(null);   // blocks account pre-hijacking
                        existing.setEmailVerified(true);
                    }
                    return repo.save(existing);
                }).orElseGet(() -> {
                    User u = new User();
                    u.setEmail(e);
                    u.setName(name != null && !name.isBlank() ? name : e);
                    u.setGoogleSub(sub);
                    u.setEmailVerified(true);
                    u.setPasswordHash(null);              // Google-only: no password
                    return repo.save(u);
                }));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
