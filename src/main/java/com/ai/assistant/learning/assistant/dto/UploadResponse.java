package com.ai.assistant.learning.assistant.dto;

public record UploadResponse(String slug, String title, int version, int sections,
                             boolean created, boolean indexed) {
    public UploadResponse withIndexed(boolean value) {
        return new UploadResponse(slug, title, version, sections, created, value);
    }
}
