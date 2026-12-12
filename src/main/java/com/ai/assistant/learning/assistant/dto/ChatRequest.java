package com.ai.assistant.learning.assistant.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ChatRequest(
        @NotBlank @Size(max = 2000) String message,
        @Pattern(regexp = "[a-z0-9-]{1,100}") String topicSlug,   // topic the user is reading (optional)
        Boolean webSearch,                                         // default true
        @Size(max = 12) List<@Valid ChatTurn> history) {

    public boolean useWeb() { return webSearch == null || webSearch; }

    public List<ChatTurn> safeHistory() { return history == null ? List.of() : history; }
}
