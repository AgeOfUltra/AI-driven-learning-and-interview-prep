package com.ai.assistant.learning.assistant.service.McpService;

import com.ai.assistant.learning.assistant.dto.WebHit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Web search through the Tavily REST API (built for LLM use). Returns an empty list when no key is
 * configured or the call fails, so chat keeps working with notes only. Results are untrusted text.
 */
@Component
public class WebSearchClient {
    private static final Logger log = LoggerFactory.getLogger(WebSearchClient.class);

    private final RestClient http;
    private final String apiKey;
    private final int maxResults;

    public WebSearchClient(@Value("${app.search.tavily-api-key:}") String apiKey,
                           @Value("${app.search.max-results:5}") int maxResults) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.maxResults = maxResults;
        var jdk = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(jdk);
        factory.setReadTimeout(Duration.ofSeconds(12));
        this.http = RestClient.builder().baseUrl("https://api.tavily.com").requestFactory(factory).build();
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public List<WebHit> search(String query) {
        if (!isConfigured() || query == null || query.isBlank()) return List.of();
        try {
            Map<String, Object> body = Map.of(
                    "query", cut(query.trim(), 300),
                    "max_results", maxResults,
                    "search_depth", "basic",
                    "include_answer", false);
            Map<String, Object> res = http.post().uri("/search")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            return parse(res);
        } catch (RuntimeException e) {
            log.warn("Web search failed: {}", e.getMessage());     // never log the key
            return List.of();
        }
    }

    private static List<WebHit> parse(Map<String, Object> res) {
        List<WebHit> hits = new ArrayList<>();
        if (res == null || !(res.get("results") instanceof List<?> results)) return hits;
        for (Object o : results) {
            if (!(o instanceof Map<?, ?> m)) continue;
            String url = str(m.get("url"));
            if (!url.startsWith("https://") && !url.startsWith("http://")) continue;   // no javascript: etc.
            String title = str(m.get("title"));
            hits.add(new WebHit(title.isEmpty() ? url : cut(title, 200), url, cut(str(m.get("content")), 800)));
        }
        return hits;
    }

    private static String str(Object o) { return o == null ? "" : o.toString().trim(); }

    private static String cut(String s, int max) { return s.length() <= max ? s : s.substring(0, max); }
}
