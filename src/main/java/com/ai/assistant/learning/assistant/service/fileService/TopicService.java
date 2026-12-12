package com.ai.assistant.learning.assistant.service.fileService;

import com.ai.assistant.learning.assistant.common.ApiException;
import com.ai.assistant.learning.assistant.dto.TopicDetail;
import com.ai.assistant.learning.assistant.dto.TopicSummary;
import com.ai.assistant.learning.assistant.dto.UploadResponse;
import com.ai.assistant.learning.assistant.repo.TopicRepository;
import com.ai.assistant.learning.assistant.topic.Section;
import com.ai.assistant.learning.assistant.topic.Topic;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class TopicService {
    private final TopicRepository repo;
    private final MarkdownParser parser;

    /** Create the topic, or replace it (version + 1) when a topic with the same slug exists. */
    @Transactional
    public UploadResponse upload(MultipartFile file) {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lower = filename.toLowerCase(Locale.ROOT);
        if (file.isEmpty())
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "The file is empty");
        if (!lower.endsWith(".md") && !lower.endsWith(".markdown"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_FILE_TYPE", "Only .md or .markdown files are accepted");

        MarkdownParser.ParsedTopic p = parser.parse(filename, decode(file));

        Topic topic = repo.findBySlug(p.slug()).orElse(null);
        boolean created = topic == null;
        if (created) {
            topic = new Topic();
            topic.setSlug(p.slug());
        } else {
            topic.setVersion(topic.getVersion() + 1);
        }
        topic.setTitle(p.title());
        topic.setTags(String.join(",", p.tags()));
        topic.setDifficulty(p.difficulty());
        topic.setContentMd(p.bodyMd());
        topic.setUpdatedAt(Instant.now());

        topic.getSections().clear();                       // orphanRemoval deletes the old sections
        for (MarkdownParser.ParsedSection ps : p.sections()) {
            Section s = new Section();
            s.setTopic(topic);
            s.setHeading(ps.heading());
            s.setHeadingLevel(ps.level());
            s.setContentMd(ps.contentMd());
            s.setSortOrder(ps.sortOrder());
            topic.getSections().add(s);
        }
        topic.setSectionCount(p.sections().size());

        Topic saved = repo.saveAndFlush(topic);
        return new UploadResponse(saved.getSlug(), saved.getTitle(), saved.getVersion(),
                saved.getSectionCount(), created, false);
    }

    @Transactional(readOnly = true)
    public List<TopicSummary> list() {
        return repo.findAllByOrderByUpdatedAtDesc().stream().map(TopicSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public TopicDetail get(String slug) {
        return repo.findBySlug(slug).map(TopicDetail::from).orElseThrow(this::notFound);
    }

    /** Title of a topic, or null when the slug is unknown. */
    @Transactional(readOnly = true)
    public String titleOrNull(String slug) {
        return repo.findBySlug(slug).map(Topic::getTitle).orElse(null);
    }

    @Transactional
    public void delete(String slug) {
        repo.delete(repo.findBySlug(slug).orElseThrow(this::notFound));
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "TOPIC_NOT_FOUND", "Topic not found");
    }

    private static String decode(MultipartFile file) {
        try {
            String s = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(file.getBytes())).toString();
            if (s.indexOf('\0') >= 0)
                throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_FILE_TYPE", "This does not look like a text file");
            return s;
        } catch (CharacterCodingException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_ENCODING", "The file must be UTF-8 text");
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "READ_FAILED", "Could not read the uploaded file");
        }
    }
}
