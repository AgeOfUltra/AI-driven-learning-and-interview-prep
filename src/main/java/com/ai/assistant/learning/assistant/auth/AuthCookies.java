package com.ai.assistant.learning.assistant.auth;


import com.ai.assistant.learning.assistant.service.authService.JwtService;
import com.ai.assistant.learning.assistant.user.User;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AuthCookies {
    public static final String NAME = "access_token";

    private final JwtService jwt;
    private final boolean secure;

    AuthCookies(JwtService jwt, @Value("${app.cookie-secure}") boolean secure) {
        this.jwt = jwt;
        this.secure = secure;
    }

    public void add(HttpServletResponse res, User user) {
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, jwt.generate(user))
                .httpOnly(true).secure(secure).sameSite("Lax").path("/")
                .maxAge(jwt.ttlSeconds()).build().toString());
    }

    public void clear(HttpServletResponse res) {
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, "")
                .httpOnly(true).secure(secure).sameSite("Lax").path("/")
                .maxAge(0).build().toString());
    }
}
