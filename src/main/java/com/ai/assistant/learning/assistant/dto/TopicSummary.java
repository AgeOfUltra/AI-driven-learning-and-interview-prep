package com.ai.assistant.learning.assistant.dto;

import com.ai.assistant.learning.assistant.topic.Topic;

import java.time.Instant;
import java.util.List;

public record TopicSummary(String slug, String title, List<String> tags, String difficulty,
                           int version, int sectionCount, Instant updatedAt) {
    public static TopicSummary from(Topic t) {
        return new TopicSummary(t.getSlug(), t.getTitle(), t.tagList(), t.getDifficulty(),
                t.getVersion(), t.getSectionCount(), t.getUpdatedAt());
    }
}
