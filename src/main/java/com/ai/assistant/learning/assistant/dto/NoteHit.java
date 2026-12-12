package com.ai.assistant.learning.assistant.dto;

/** One passage found in the uploaded study notes. */
public record NoteHit(String topicSlug, String topicTitle, String heading, int sectionOrder,
                      String text, double score) {}
