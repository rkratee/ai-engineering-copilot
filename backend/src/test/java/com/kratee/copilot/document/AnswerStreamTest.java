package com.kratee.copilot.document;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@DisabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class AnswerStreamTest {

    @Autowired SearchService searchService;
    @Autowired AnswerService answerService;

    @Test
    void printsPieces() {
        String question = "What are Kratee's technical skills?";
        List<ScoredChunk> chunks = searchService.searchWithThreshold(2L, question);
        long start = System.currentTimeMillis();

        answerService.askStream(question, chunks,
                piece -> System.out.println("PIECE at " + (System.currentTimeMillis() - start) + " ms: " + piece));
    }
}