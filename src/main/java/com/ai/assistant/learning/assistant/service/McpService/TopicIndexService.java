package com.ai.assistant.learning.assistant.service.McpService;

import com.ai.assistant.learning.assistant.dto.ReindexResponse;
import com.ai.assistant.learning.assistant.dto.SectionDto;
import com.ai.assistant.learning.assistant.dto.TopicDetail;
import com.ai.assistant.learning.assistant.dto.TopicSummary;
import com.ai.assistant.learning.assistant.service.fileService.TopicService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Keeps the vector store in step with the topics table: chunk each section, embed, store.
 * Runs outside the upload transaction, so a model or network error never loses an upload.
 */
@Slf4j
@Service
public class TopicIndexService {

    /** all-MiniLM-L6-v2 reads about 256 word pieces, so keep chunks short (about 900 characters). */
    static final int MAX_CHUNK_CHARS = 900;

    private final VectorStore vectorStore;
    private final TopicService topics;

    public TopicIndexService(VectorStore vectorStore, TopicService topics) {
        this.vectorStore = vectorStore;
        this.topics = topics;
    }

    /** Replaces all vectors of the topic. Returns the number of chunks stored. */
    public int index(TopicDetail t) {
        remove(t.slug());
        List<Document> docs = new ArrayList<>();
        for (SectionDto s : t.sections()) {
            for (String chunk : SectionChunker.chunk(s.contentMd(), MAX_CHUNK_CHARS)) {
                Map<String, Object> meta = Map.of(
                        "topicSlug", t.slug(),
                        "topicTitle", t.title(),
                        "heading", s.heading(),
                        "sectionOrder", s.order(),
                        "topicVersion", t.version());
                docs.add(Document.builder()
                        .text("Topic: " + t.title() + " > " + s.heading() + "\n\n" + chunk)
                        .metadata(meta)
                        .build());
            }
        }
        if (!docs.isEmpty()) vectorStore.add(docs);
        log.info("Indexed topic '{}' as {} chunks", t.slug(), docs.size());
        return docs.size();
    }

    public boolean tryIndex(TopicDetail t) {
        try {
            index(t);
            return true;
        } catch (RuntimeException e) {
            log.error("Indexing failed for topic '{}'", t.slug(), e);
            return false;
        }
    }

    public void remove(String slug) {
        vectorStore.delete(new FilterExpressionBuilder().eq("topicSlug", slug).build());
    }

    public void tryRemove(String slug) {
        try {
            remove(slug);
        } catch (RuntimeException e) {
            log.error("Could not remove vectors of topic '{}'", slug, e);
        }
    }

    public ReindexResponse reindexAll() {
        List<TopicSummary> all = topics.list();
        int failed = 0;
        for (TopicSummary s : all) if (!tryIndex(topics.get(s.slug()))) failed++;
        return new ReindexResponse(all.size(), failed);
    }
}
