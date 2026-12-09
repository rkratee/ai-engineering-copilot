package com.kratee.copilot.document;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/ask")
public class AskController {

    private final SearchService searchService;
    private final AnswerService answerService;
    private final AnswerCache answerCache;

    public AskController(SearchService searchService, AnswerService answerService,
                         AnswerCache answerCache) {
        this.searchService = searchService;
        this.answerService = answerService;
        this.answerCache = answerCache;
    }

    @PostMapping
    public AskResponse ask(@Valid @RequestBody AskRequest request, Authentication auth) {
        Long ownerId = Long.valueOf(auth.getName());

        Optional<AnswerCache.CachedAnswer> cached = answerCache.get(ownerId, request.question());
        if (cached.isPresent()) {
            return new AskResponse(cached.get().answer(), cached.get().pages());
        }

        List<ScoredChunk> chunks = searchService.searchWithThreshold(ownerId, request.question());

        if (chunks.isEmpty()) {
            return new AskResponse("I could not find that in your documents", List.of());
        }

        String answer = answerService.askRaw(request.question(), chunks);

        List<Integer> pages = chunks.stream()
                .map(c -> c.chunk().getPage())
                .distinct()
                .sorted()
                .toList();

        answerCache.put(ownerId, request.question(), new AnswerCache.CachedAnswer(answer, pages));
        return new AskResponse(answer, pages);
    }
}