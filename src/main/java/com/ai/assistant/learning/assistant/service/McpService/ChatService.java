package com.ai.assistant.learning.assistant.service.McpService;

import com.ai.assistant.learning.assistant.dto.ChatEvent;
import com.ai.assistant.learning.assistant.dto.ChatRequest;
import com.ai.assistant.learning.assistant.dto.NoteHit;
import com.ai.assistant.learning.assistant.dto.WebHit;
import com.ai.assistant.learning.assistant.service.fileService.TopicService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * Answers a question in three steps: search the notes, search the web, then ask the model for an answer
 * with both as context. The retrieval is done in code (not left to the model), so every question is
 * grounded the same way and the sources shown in the UI are exactly the ones the model was given.
 */
@Slf4j
@Service
public class ChatService {

    private final LlmClient llm;
    private final ResearchService research;
    private final TopicService topics;

    public ChatService(LlmClient llm, ResearchService research, TopicService topics) {
        this.llm = llm;
        this.research = research;
        this.topics = topics;
    }

    public Flux<ChatEvent> stream(ChatRequest req) {
        return Flux.defer(() -> {
                    String topicTitle = req.topicSlug() == null ? null : topics.titleOrNull(req.topicSlug());
                    // "explain this" alone says nothing, so add the topic name to what we search for
                    String query = topicTitle == null ? req.message() : topicTitle + ": " + req.message();

                    List<NoteHit> notes = research.searchNotes(query, req.topicSlug());
                    List<WebHit> web = req.useWeb() ? research.searchWeb(query) : List.of();

                    Flux<ChatEvent> head = Flux.empty();
                    if (req.useWeb() && !research.webEnabled())
                        head = Flux.just(ChatEvent.notice("Web search is off: TAVILY_API_KEY is not set on the server."));

                    String prompt = PromptBuilder.user(req.message(), topicTitle, notes, web, req.safeHistory());

                    // the Worker returns the whole answer at once, so it reaches the UI as one "token" event
                    Flux<ChatEvent> tokens = Mono.fromCallable(() -> llm.complete(PromptBuilder.SYSTEM, prompt))
                            .subscribeOn(Schedulers.boundedElastic())
                            .map(ChatEvent::token)
                            .flux();

                    return Flux.concat(
                            head,
                            Flux.just(ChatEvent.sources(PromptBuilder.sources(notes, web))),
                            tokens,
                            Flux.just(ChatEvent.done()));
                })
                .subscribeOn(Schedulers.boundedElastic())          // retrieval is blocking (JDBC + HTTP)
                .onErrorResume(e -> {
                    log.error("Chat failed", e);
                    return Flux.just(ChatEvent.error("The assistant ran into a problem. Please try again."));
                });
    }
}