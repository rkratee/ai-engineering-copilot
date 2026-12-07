package com.kratee.copilot.document;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/ask/stream")
public class AskStreamController {

    private final SearchService searchService;
    private final AnswerService answerService;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public AskStreamController(SearchService searchService, AnswerService answerService) {
        this.searchService = searchService;
        this.answerService = answerService;
    }

    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter ask(@Valid @RequestBody AskRequest request, Authentication auth) {
        Long ownerId = Long.valueOf(auth.getName());
        SseEmitter emitter = new SseEmitter(60_000L);

        executor.execute(() -> {
            try {
                List<ScoredChunk> chunks = searchService.searchWithThreshold(ownerId, request.question());
                if (chunks.isEmpty()) {
                    emitter.send(SseEmitter.event().name("answer")
                            .data("I could not find that in your documents"));
                    emitter.complete();
                    return;
                }
                answerService.askStream(request.question(), chunks, piece -> {
                    try {
                        emitter.send(SseEmitter.event().name("answer").data(piece));
                    } catch (IOException e) {
                        throw new IllegalStateException("Client disconnected", e);
                    }
                });
                List<Integer> pages = chunks.stream()
                        .map(c -> c.chunk().getPage()).distinct().sorted().toList();
                emitter.send(SseEmitter.event().name("pages").data(pages));
                emitter.complete();
            } catch (AnswerServiceBusyException e) {
                sendError(emitter, "The answer service is busy, please try again");
            } catch (Exception e) {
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