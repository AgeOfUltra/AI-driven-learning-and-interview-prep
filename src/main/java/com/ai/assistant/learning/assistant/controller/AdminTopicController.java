package com.ai.assistant.learning.assistant.controller;

import com.ai.assistant.learning.assistant.dto.ReindexResponse;
import com.ai.assistant.learning.assistant.dto.TopicSummary;
import com.ai.assistant.learning.assistant.dto.UploadResponse;
import com.ai.assistant.learning.assistant.service.McpService.TopicIndexService;
import com.ai.assistant.learning.assistant.service.fileService.TopicService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/** Admin only: the URL rule in SecurityConfig and @PreAuthorize both enforce it. */
@RestController
@RequestMapping("/api/admin/topics")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTopicController {
    private final TopicService topics;
    private final TopicIndexService indexer;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<UploadResponse> upload(@RequestParam("file") MultipartFile file) {
        UploadResponse saved = topics.upload(file);
        // embedding happens after the database commit; if it fails the upload is kept and can be re-indexed
        boolean indexed = indexer.tryIndex(topics.get(saved.slug()));
        return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(saved.withIndexed(indexed));
    }

    @GetMapping
    List<TopicSummary> list() {
        return topics.list();
    }

    @PostMapping("/reindex")
    ReindexResponse reindexAll() {
        return indexer.reindexAll();
    }

    @PostMapping("/{slug}/reindex")
    Map<String, Integer> reindex(@PathVariable String slug) {
        return Map.of("chunks", indexer.index(topics.get(slug)));       // 404 first if the slug is unknown
    }

    @DeleteMapping("/{slug}")
    ResponseEntity<Void> delete(@PathVariable String slug) {
        topics.delete(slug);
        indexer.tryRemove(slug);
        return ResponseEntity.noContent().build();
    }
}
