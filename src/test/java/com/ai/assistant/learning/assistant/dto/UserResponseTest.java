package com.ai.assistant.learning.assistant.dto;

import com.ai.assistant.learning.assistant.user.Role;
import com.ai.assistant.learning.assistant.user.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserResponseTest {

    @Test
    void mapsOnlyPublicUserFields() {
        User user = new User();
        user.setEmail("user@example.com");
        user.setName("Example User");
        user.setRole(Role.VIEWER);
        user.setPasswordHash("secret-hash");
        user.setGoogleSub("google-subject");

        UserResponse response = UserResponse.from(user);

        assertEquals(user.getId(), response.id());
        assertEquals(user.getEmail(), response.email());
        assertEquals(user.getName(), response.name());
        assertEquals("VIEWER", response.role());
    }
}