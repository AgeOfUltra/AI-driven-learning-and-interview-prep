package com.ai.assistant.learning.assistant.service.McpService;

import com.ai.assistant.learning.assistant.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sliding one-minute window per user. Each question can cost model and search credits. */
@Component
public class ChatRateLimiter {
    private final int limit;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public ChatRateLimiter(@Value("${app.chat.rate-limit-per-minute:15}") int limit) {
        this.limit = limit;
    }

    public void check(String userId) {
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < now - 60_000) q.pollFirst();
            if (q.size() >= limit)
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                        "Too many questions. Wait a minute and try again.");
            q.addLast(now);
        }
    }
}
