package com.ai.assistant.learning.assistant.dto;

/** One web search result (untrusted content). */
public record WebHit(String title, String url, String snippet) {}
