package com.kratee.copilot.document;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final SearchService service;

    public SearchController(SearchService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<List<SearchResult>> search(@AuthenticationPrincipal Jwt jwt,
                                                     @Valid @RequestBody SearchRequest request) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        List<SearchResult> results = service.searchWithThreshold(ownerId, request.question())
                .stream()
                .map(s -> new SearchResult(s.chunk().getDocumentId(), s.chunk().getPage(),
                        s.chunk().getText(), s.distance()))
                .toList();
        if (results.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(results);
    }
}