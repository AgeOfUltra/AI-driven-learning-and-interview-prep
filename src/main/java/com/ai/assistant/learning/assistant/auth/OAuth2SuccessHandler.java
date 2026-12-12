package com.ai.assistant.learning.assistant.auth;


import com.ai.assistant.learning.assistant.service.UserService;
import com.ai.assistant.learning.assistant.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {
    private final UserService users;
    private final AuthCookies cookies;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res,
                                        Authentication auth) throws IOException {
        OidcUser g = (OidcUser) auth.getPrincipal();

        // The temporary OAuth session is no longer needed: the JWT cookie is the only credential from here on.
        HttpSession s = req.getSession(false);
        if (s != null) s.invalidate();

        if (!Boolean.TRUE.equals(g.getEmailVerified()) || g.getEmail() == null) {
            res.sendRedirect(frontendUrl + "/login?error=google_email_unverified");
            return;
        }
        User u = users.loginWithGoogle(g.getSubject(), g.getEmail(), g.getFullName());
        cookies.add(res, u);                         // JWT in an HttpOnly cookie, never in the URL
        res.sendRedirect(frontendUrl + "/dashboard");
    }
}
