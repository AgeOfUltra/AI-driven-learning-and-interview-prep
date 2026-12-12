package com.ai.assistant.learning.assistant.service.McpService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Calls the Cloudflare Worker that runs the chat model. The API key stays on the server. */
@Component
public class LlmClient {
    private final RestClient http;
    private final String url;
    private final String apiKey;

    public LlmClient(@Value("${app.llm.url}") String url,
                     @Value("${app.llm.api-key:}") String apiKey) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(90));
        this.http = RestClient.builder().requestFactory(factory).build();
        this.url = url;
        this.apiKey = apiKey;
    }

    public String complete(String system, String user) {
        if (apiKey.isBlank()) throw new IllegalStateException("LLM_API_KEY is not set");

        Reply reply = http.post()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("messages", List.of(
                        Map.of("role", "system", "content", system),
                        Map.of("role", "user", "content", user))))
                .retrieve()                       // 4xx and 5xx throw an exception
                .body(Reply.class);

        if (reply == null || reply.answer() == null || reply.answer().isBlank())
            throw new IllegalStateException("The model returned an empty answer");
        return reply.answer();
    }

    record Reply(String answer) {}
}
