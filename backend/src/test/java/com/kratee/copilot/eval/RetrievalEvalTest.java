package com.kratee.copilot.eval;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.kratee.copilot.document.Document;
import com.kratee.copilot.document.DocumentRepository;
import com.kratee.copilot.document.ScoredChunk;
import com.kratee.copilot.document.SearchService;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@EnabledIfSystemProperty(named = "eval", matches = "true")
class RetrievalEvalTest {

    private static final Long OWNER_ID = 2L;
    private static final double[] CUTOFFS = {0.30, 0.35, 0.40, 0.45, 0.50, 0.55, 0.60};

    private record Found(String document, int page, double distance) {}

    @Autowired
    SearchService searchService;

    @Autowired
    DocumentRepository documents;

    private final Map<UUID, String> fileNames = new HashMap<>();

    @Test
    void measureRetrievalAtDifferentCutoffs() throws IOException {
        EvalQuestion[] questions = loadQuestions();
        assertEquals(36, questions.length);

        Map<Integer, List<Found>> results = new HashMap<>();
        System.out.println();
        System.out.println("=== Closest chunk for every question ===");
        for (EvalQuestion q : questions) {
            List<Found> found = new ArrayList<>();
            for (ScoredChunk s : searchService.searchScored(OWNER_ID, q.question())) {
                found.add(new Found(fileNameOf(s.chunk().getDocumentId()),
                        s.chunk().getPage(), s.distance()));
            }
            results.put(q.id(), found);
            System.out.println(describe(q, found));
        }

        System.out.println();
        System.out.println("=== Score per cutoff (distance <= cutoff is kept) ===");
        for (double cutoff : CUTOFFS) {
            int answerableHits = 0;
            int answerableTotal = 0;
            int noMatchHits = 0;
            int noMatchTotal = 0;
            for (EvalQuestion q : questions) {
                boolean hit = isHit(q, results.get(q.id()), cutoff);
                if (q.expectMatch()) {
                    answerableTotal++;
                    if (hit) answerableHits++;
                } else {
                    noMatchTotal++;
                    if (hit) noMatchHits++;
                }
            }
            int hits = answerableHits + noMatchHits;
            System.out.printf("cutoff %.2f: %d/%d (%.0f%%)  with answer %d/%d  no match %d/%d%n",
                    cutoff, hits, questions.length, 100.0 * hits / questions.length,
                    answerableHits, answerableTotal, noMatchHits, noMatchTotal);
        }
        System.out.println();
    }

    private boolean isHit(EvalQuestion q, List<Found> found, double cutoff) {
        List<Found> kept = found.stream().filter(f -> f.distance() <= cutoff).toList();
        if (!q.expectMatch()) {
            return kept.isEmpty();
        }
        return kept.stream().anyMatch(f ->
                f.document().equalsIgnoreCase(q.document()) && q.pages().contains(f.page()));
    }

    private String describe(EvalQuestion q, List<Found> found) {
        if (found.isEmpty()) {
            return "#" + q.id() + " no chunks at all";
        }
        Found best = found.get(0);
        boolean right = q.expectMatch()
                && best.document().equalsIgnoreCase(q.document())
                && q.pages().contains(best.page());
        String verdict = !q.expectMatch() ? "no-match question" : (right ? "closest is right" : "closest is WRONG");
        return String.format("#%d distance %.3f page %d (%s) - %s",
                q.id(), best.distance(), best.page(), best.document(), verdict);
    }

    private String fileNameOf(UUID documentId) {
        return fileNames.computeIfAbsent(documentId,
                id -> documents.findById(id).map(Document::getFileName).orElse("unknown"));
    }

    private EvalQuestion[] loadQuestions() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/eval/questions.json")) {
            return new ObjectMapper().readValue(in, EvalQuestion[].class);
        }
    }
}