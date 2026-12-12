package com.ai.assistant.learning.assistant.controller;

import com.ai.assistant.learning.assistant.dto.TopicDetail;
import com.ai.assistant.learning.assistant.dto.TopicSummary;
import com.ai.assistant.learning.assistant.service.fileService.TopicService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read-only view for any logged-in user. */
@RestController
@RequestMapping("/api/topics")
@RequiredArgsConstructor
public class TopicController {
    private final TopicService topics;

    @GetMapping
    List<TopicSummary> list() {
        return topics.list();
    }

    @GetMapping("/{slug}")
    TopicDetail get(@PathVariable String slug) {
        return topics.get(slug);
    }
}
