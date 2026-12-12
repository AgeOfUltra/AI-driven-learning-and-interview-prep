package com.ai.assistant.learning.assistant.topic;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "sections")
@Getter @Setter @NoArgsConstructor
public class Section {
    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    private Topic topic;

    @Column(nullable = false, length = 300)
    private String heading;

    @Column(name = "heading_level", nullable = false)
    private int headingLevel;

    @Column(name = "content_md", nullable = false, columnDefinition = "text")
    private String contentMd;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
