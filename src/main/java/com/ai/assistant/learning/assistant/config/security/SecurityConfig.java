package com.ai.assistant.learning.assistant.config.security;

import com.ai.assistant.learning.assistant.auth.JwtAuthFilter;
import com.ai.assistant.learning.assistant.auth.OAuth2SuccessHandler;
import com.ai.assistant.learning.assistant.service.authService.JwtService;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain chain(HttpSecurity http, JwtService jwt, OAuth2SuccessHandler oauthSuccess,
                              @Value("${app.frontend-url}") String frontendUrl) throws Exception {
        http
                .csrf(csrf -> csrf.disable())   // SameSite=Lax cookie + JSON/multipart API; revisit if the frontend moves to another site
                .authorizeHttpRequests(a -> a
                        // forwards to /index.html and error pages must not be blocked a second time
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        // public: only the ways to sign in, and the health check
                        .requestMatchers("/api/auth/signup", "/api/auth/login", "/api/auth/logout",
                                "/oauth2/**", "/login/oauth2/**", "/actuator/health").permitAll()
                        // The frontend handles page-level authentication after its shell has loaded.
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/login", "/signup", "/dashboard",
                                "/admin", "/error", "/topics/*", "/assets/**", "/favicon.*").permitAll()
                        // admin only
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // the MCP server calls paid APIs and has no per-user rate limit yet, so admins only
                        .requestMatchers("/mcp", "/mcp/**").hasRole("ADMIN")
                        // everything else needs a valid login
                        .anyRequest().authenticated())
                .oauth2Login(o -> o
                        // our React page is the login page; stops Spring from generating its own at /login
                        .loginPage("/login")
                        .successHandler(oauthSuccess)
                        .failureHandler((req, res, ex) -> res.sendRedirect(frontendUrl + "/login?error=google_failed")))
                .exceptionHandling(e -> e
                        // not logged in (or token expired) -> 401; the React app sends the user to /error?code=401
                        .authenticationEntryPoint((req, res, ex) ->
                                json(res, 401, "UNAUTHENTICATED", "Log in to continue"))
                        // logged in but not an admin -> 403; React sends the user to /error?code=403
                        .accessDeniedHandler((req, res, ex) ->
                                json(res, 403, "FORBIDDEN", "You do not have access to this page")))
                .addFilterBefore(new JwtAuthFilter(jwt), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void json(HttpServletResponse res, int status, String code, String message) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}