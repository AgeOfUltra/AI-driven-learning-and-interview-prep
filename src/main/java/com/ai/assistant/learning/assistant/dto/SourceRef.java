package com.ai.assistant.learning.assistant.dto;

/** What the UI shows under an answer. id is the marker the model cites: N1, N2 (notes) or W1, W2 (web). */
public record SourceRef(String id, String kind, String title, String slug, Integer section, String url) {}
