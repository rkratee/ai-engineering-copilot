package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@DisabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class SearchServiceTest {

    @Autowired
    private SearchService searchService;

    @Test
    void findsChunksForOwnersQuestion() {
        List<DocumentChunk> chunks = searchService.search(2L, "What are Kratee's skills?");

        chunks.forEach(c -> System.out.println(
                c.getChunkIndex() + " | " + c.getText().substring(0, Math.min(80, c.getText().length()))));

        assertFalse(chunks.isEmpty());
    }

    @Test
    void showsDistancesForTwoQuestions() {
        String[] questions = {"What are Kratee's skills?", "How do I bake a chocolate cake?"};
        for (String q : questions) {
            System.out.println("QUESTION: " + q);
            searchService.searchWithThreshold(2L, q).forEach(s ->
                    System.out.println(s.distance() + " | " + s.chunk().getChunkIndex()));
        }
    }
}