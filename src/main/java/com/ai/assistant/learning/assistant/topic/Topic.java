package com.ai.assistant.learning.assistant.topic;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "topics")
@Getter @Setter @NoArgsConstructor
public class Topic {
    @Id
    private UUID id = UUID.randomUUID();

    @Column(nullable = false, unique = true, length = 100)
    private String slug;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 500)
    private String tags = "";

    @Column(length = 20)
    private String difficulty;

    @Column(name = "content_md", nullable = false, columnDefinition = "text")
    private String contentMd;

    @Column(nullable = false)
    private int version = 1;

    @Column(name = "section_count", nullable = false)
    private int sectionCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "topic", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<Section> sections = new ArrayList<>();

    public List<String> tagList() {
        return tags == null || tags.isBlank() ? List.of() : List.of(tags.split(","));
    }
}
