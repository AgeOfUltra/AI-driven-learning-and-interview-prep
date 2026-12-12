package com.ai.assistant.learning.assistant.service.McpService;

import com.ai.assistant.learning.assistant.dto.ChatEvent;
import com.ai.assistant.learning.assistant.dto.ChatRequest;
import com.ai.assistant.learning.assistant.dto.NoteHit;
import com.ai.assistant.learning.assistant.dto.WebHit;
import com.ai.assistant.learning.assistant.service.fileService.TopicService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * Answers a question in three steps: search the notes, search the web, then stream the model's answer
 * with both as context. The retrieval is done in code (not left to the model), so every question is
 * grounded the same way and the sources shown in the UI are exactly the ones the model was given.
 */
@Service
public class ChatService {
    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatClient chat;
    private final ResearchService research;
    private final TopicService topics;

    public ChatService(ChatClient.Builder builder, ResearchService research, TopicService topics) {
        this.chat = builder.build();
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

                    Prompt prompt = new Prompt(List.of(
                            new SystemMessage(PromptBuilder.SYSTEM),
                            new UserMessage(PromptBuilder.user(req.message(), topicTitle, notes, web, req.safeHistory()))));

                    Flux<ChatEvent> tokens = chat.prompt(prompt).stream().content().map(ChatEvent::token);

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
