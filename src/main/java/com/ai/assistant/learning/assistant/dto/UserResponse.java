package com.ai.assistant.learning.assistant.dto;

import com.ai.assistant.learning.assistant.user.User;

import java.util.UUID;

public record UserResponse(UUID id, String email, String name, String role) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getName(), u.getRole().name());
    }
}
