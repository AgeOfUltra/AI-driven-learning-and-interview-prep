package com.ai.assistant.learning.assistant.service.McpService;

import com.ai.assistant.learning.assistant.dto.NoteHit;
import com.ai.assistant.learning.assistant.dto.WebHit;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The two ways of gathering information. Used by the chat panel directly and by the MCP tools,
 * so both always behave the same.
 */
@Service
public class ResearchService {
    private final VectorStore vectorStore;
    private final WebSearchClient web;
    private final int topK;
    private final double minScore;

    public ResearchService(VectorStore vectorStore, WebSearchClient web,
                           @Value("${app.rag.top-k:5}") int topK,
                           @Value("${app.rag.min-score:0.30}") double minScore) {
        this.vectorStore = vectorStore;
        this.web = web;
        this.topK = topK;
        this.minScore = minScore;
    }

    /** Vector search over the uploaded topics. Passages from preferSlug (the topic being read) come first. */
    public List<NoteHit> searchNotes(String query, String preferSlug) {
        List<Document> docs = vectorStore.similaritySearch(SearchRequest.builder()
                .query(query)
                .topK(topK * 3)
                .similarityThreshold(minScore)
                .build());
        return docs.stream()
                .map(ResearchService::toHit)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing((NoteHit h) -> !Objects.equals(h.topicSlug(), preferSlug))
                        .thenComparing(NoteHit::score, Comparator.reverseOrder()))
                .limit(topK)
                .toList();
    }

    public List<WebHit> searchWeb(String query) {
        return web.search(query);
    }

    public boolean webEnabled() {
        return web.isConfigured();
    }

    private static NoteHit toHit(Document d) {
        Map<String, Object> m = d.getMetadata();
        if (!(m.get("topicSlug") instanceof String slug)) return null;
        String text = d.getText() == null ? "" : d.getText();
        int cut = text.indexOf("\n\n");
        if (text.startsWith("Topic: ") && cut > 0) text = text.substring(cut + 2);   // drop the header added when indexing
        return new NoteHit(slug,
                String.valueOf(m.getOrDefault("topicTitle", slug)),
                String.valueOf(m.getOrDefault("heading", "")),
                m.get("sectionOrder") instanceof Number n ? n.intValue() : 0,
                text,
                d.getScore() == null ? 0 : d.getScore());
    }
}
