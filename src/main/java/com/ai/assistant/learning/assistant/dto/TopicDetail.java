package com.ai.assistant.learning.assistant.dto;

import com.ai.assistant.learning.assistant.topic.Topic;

import java.time.Instant;
import java.util.List;

public record TopicDetail(String slug, String title, List<String> tags, String difficulty,
                          int version, Instant updatedAt, List<SectionDto> sections) {
    public static TopicDetail from(Topic t) {
        return new TopicDetail(t.getSlug(), t.getTitle(), t.tagList(), t.getDifficulty(),
                t.getVersion(), t.getUpdatedAt(),
                t.getSections().stream().map(SectionDto::from).toList());
    }
}
