package com.ai.assistant.learning.assistant.controller;

import com.ai.assistant.learning.assistant.dto.ChatEvent;
import com.ai.assistant.learning.assistant.dto.ChatRequest;
import com.ai.assistant.learning.assistant.service.McpService.ChatRateLimiter;
import com.ai.assistant.learning.assistant.service.McpService.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/** Any logged-in user (viewer or admin). Streams the answer as server-sent events. */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chat;
    private final ChatRateLimiter limiter;

    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<ChatEvent> ask(@Valid @RequestBody ChatRequest request, Authentication auth) {
        limiter.check(auth.getName());          // throws 429 as normal JSON before the stream starts
        return chat.stream(request);
    }
}
