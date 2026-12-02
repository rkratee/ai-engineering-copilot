package com.kratee.copilot.document;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ask")
public class AskController {

    private final SearchService searchService;
    private final AnswerService answerService;

    public AskController(SearchService searchService, AnswerService answerService) {
        this.searchService = searchService;
        this.answerService = answerService;
    }

    @PostMapping
    public AskResponse ask(@Valid @RequestBody AskRequest request, Authentication auth) {
        Long ownerId = Long.valueOf(auth.getName());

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

        return new AskResponse(answer, pages);
    }
}