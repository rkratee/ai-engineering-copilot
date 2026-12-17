package com.kratee.copilot.document;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@DisabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class AnswerServiceTest {

    @Autowired
    private SearchService searchService;

    @Autowired
    private AnswerService answerService;

    @Test
    void printsRawAnswer() {
        String question = "What are Kratee's skills?";
        List<ScoredChunk> chunks = searchService.searchWithThreshold(2L, question);
        System.out.println("RAW: " + answerService.askRaw(question, chunks));
    }
}