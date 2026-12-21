package com.kratee.copilot.document;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.kratee.copilot.usage.SpendLimitService;
import com.kratee.copilot.usage.UsageService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/ask/stream")
public class AskStreamController {

    private static final Logger log = LoggerFactory.getLogger(AskStreamController.class);

    private final SearchService searchService;
    private final AnswerService answerService;
    private final AnswerCache answerCache;
    private final UsageService usageService;
    private final SpendLimitService spendLimitService;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public AskStreamController(SearchService searchService, AnswerService answerService,
                               AnswerCache answerCache, UsageService usageService,
                               SpendLimitService spendLimitService) {
        this.searchService = searchService;
        this.answerService = answerService;
        this.answerCache = answerCache;
        this.usageService = usageService;
        this.spendLimitService = spendLimitService;
    }

    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter ask(@Valid @RequestBody AskRequest request, Authentication auth) {
        Long ownerId = Long.valueOf(auth.getName());
        SseEmitter emitter = new SseEmitter(60_000L);

        executor.execute(() -> {
            try {
                Optional<AnswerCache.CachedAnswer> cached =
                        answerCache.get(ownerId, request.question());
                if (cached.isPresent()) {
                    emitter.send(SseEmitter.event().name("answer").data(cached.get().answer()));
                    emitter.send(SseEmitter.event().name("pages").data(cached.get().pages()));
                    emitter.complete();
                    return;
                }

                List<ScoredChunk> chunks = searchService.searchWithThreshold(ownerId, request.question());
                if (chunks.isEmpty()) {
                    emitter.send(SseEmitter.event().name("answer")
                            .data("I could not find that in your documents"));
                    emitter.complete();
                    return;
                }

                if (spendLimitService.isOverLimit(ownerId)) {
                    sendError(emitter, "Daily usage limit reached, please try again tomorrow");
                    return;
                }

                StringBuilder fullAnswer = new StringBuilder();
                TokenUsage usage = answerService.askStream(request.question(), chunks, piece -> {
                    fullAnswer.append(piece);
                    try {
                        emitter.send(SseEmitter.event().name("answer").data(piece));
                    } catch (IOException e) {
                        throw new IllegalStateException("Client disconnected", e);
                    }
                });

                usageService.record(ownerId, "answer", AnswerService.MODEL,
                        usage.inputTokens(), usage.outputTokens());

                List<Integer> pages = chunks.stream()
                        .map(c -> c.chunk().getPage()).distinct().sorted().toList();
                emitter.send(SseEmitter.event().name("pages").data(pages));

                if (fullAnswer.length() > 0) {
                    answerCache.put(ownerId, request.question(),
                            new AnswerCache.CachedAnswer(fullAnswer.toString(), pages));
                }
                emitter.complete();
            } catch (EmbeddingBusyException e) {
                log.warn("Embedding service busy while answering for owner {}", ownerId);
                sendError(emitter, "The search service is busy, please try again");
            } catch (AnswerServiceBusyException e) {
                log.warn("Answer service busy while answering for owner {}", ownerId);
                sendError(emitter, "The answer service is busy, please try again");
            } catch (Exception e) {
                log.error("Streaming answer failed for owner {}", ownerId, e);
                sendError(emitter, "Something went wrong, please try again");
            }
        });
        return emitter;
    }

    private void sendError(SseEmitter emitter, String message) {
        try {
            emitter.send(SseEmitter.event().name("error").data(message));
        } catch (IOException ignored) {
        }
        emitter.complete();
    }
}