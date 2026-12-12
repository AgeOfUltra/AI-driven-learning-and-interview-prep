package com.ai.assistant.learning.assistant.repo;

import com.ai.assistant.learning.assistant.topic.Topic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TopicRepository extends JpaRepository<Topic, UUID> {
    Optional<Topic> findBySlug(String slug);
    List<Topic> findAllByOrderByUpdatedAtDesc();
}
