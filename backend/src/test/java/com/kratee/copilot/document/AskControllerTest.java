package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import com.kratee.copilot.usage.SpendLimitService;
import com.kratee.copilot.usage.UsageService;

class AskControllerTest {

    private final SearchService searchService = mock(SearchService.class);
    private final AnswerService answerService = mock(AnswerService.class);
    private final AnswerCache answerCache = mock(AnswerCache.class);
    private final UsageService usageService = mock(UsageService.class);
    private final SpendLimitService spendLimitService = mock(SpendLimitService.class);
    private final AskController controller = new AskController(
            searchService, answerService, answerCache, usageService, spendLimitService);
    private final Authentication auth = new UsernamePasswordAuthenticationToken("2", null);

    @Test
    void returnsNotFoundWithoutCallingGeminiWhenNoChunks() {
        when(searchService.searchWithThreshold(2L, "cake?")).thenReturn(List.of());

        AskResponse response = controller.ask(new AskRequest("cake?"), auth);

        assertEquals("I could not find that in your documents", response.answer());
        assertTrue(response.pages().isEmpty());
        verifyNoInteractions(answerService);
        verifyNoInteractions(usageService);
    }

    @Test
    void returnsAnswerAndSortedDistinctPages() {
        DocumentChunk c1 = new DocumentChunk();
        c1.setPage(3);
        DocumentChunk c2 = new DocumentChunk();
        c2.setPage(1);
        DocumentChunk c3 = new DocumentChunk();
        c3.setPage(3);
        List<ScoredChunk> chunks = List.of(
                new ScoredChunk(c1, 0.3), new ScoredChunk(c2, 0.35), new ScoredChunk(c3, 0.4));

        when(searchService.searchWithThreshold(2L, "skills?")).thenReturn(chunks);
        when(answerService.askRaw("skills?", chunks))
                .thenReturn(new GeminiAnswer("Hello", new TokenUsage(100, 20)));

        AskResponse response = controller.ask(new AskRequest("skills?"), auth);

        assertEquals("Hello", response.answer());
        assertEquals(List.of(1, 3), response.pages());
    }

    @Test
    void propagatesBusyExceptionWhenAnswerServiceIsBusy() {
        DocumentChunk c1 = new DocumentChunk();
        c1.setPage(1);
        List<ScoredChunk> chunks = List.of(new ScoredChunk(c1, 0.3));

        when(searchService.searchWithThreshold(2L, "skills?")).thenReturn(chunks);
        when(answerService.askRaw("skills?", chunks))
                .thenThrow(new AnswerServiceBusyException("The answer service is busy, please try again", null));

        assertThrows(AnswerServiceBusyException.class,
                () -> controller.ask(new AskRequest("skills?"), auth));
    }

    @Test
    void cacheHitSkipsSearchAndGemini() {
        when(answerCache.get(2L, "skills?"))
                .thenReturn(Optional.of(new AnswerCache.CachedAnswer("Saved", List.of(2))));

        AskResponse response = controller.ask(new AskRequest("skills?"), auth);

        assertEquals("Saved", response.answer());
        assertEquals(List.of(2), response.pages());
        verifyNoInteractions(searchService);
        verifyNoInteractions(answerService);
        verifyNoInteractions(usageService);
        verifyNoInteractions(spendLimitService);
    }

    @Test
    void cacheMissSavesTheAnswer() {
        DocumentChunk c1 = new DocumentChunk();
        c1.setPage(1);
        List<ScoredChunk> chunks = List.of(new ScoredChunk(c1, 0.3));

        when(searchService.searchWithThreshold(2L, "skills?")).thenReturn(chunks);
        when(answerService.askRaw("skills?", chunks))
                .thenReturn(new GeminiAnswer("Hello", new TokenUsage(100, 20)));

        controller.ask(new AskRequest("skills?"), auth);

        verify(answerCache).put(2L, "skills?",
                new AnswerCache.CachedAnswer("Hello", List.of(1)));
    }

    @Test
    void savesTokenUsageAfterAGeminiCall() {
        DocumentChunk c1 = new DocumentChunk();
        c1.setPage(1);
        List<ScoredChunk> chunks = List.of(new ScoredChunk(c1, 0.3));

        when(searchService.searchWithThreshold(2L, "skills?")).thenReturn(chunks);
        when(answerService.askRaw("skills?", chunks))
                .thenReturn(new GeminiAnswer("Hello", new TokenUsage(100, 20)));

        controller.ask(new AskRequest("skills?"), auth);

        verify(usageService).record(2L, "answer", AnswerService.MODEL, 100, 20);
    }

    @Test
    void blocksBeforeGeminiWhenDailyLimitIsReached() {
        DocumentChunk c1 = new DocumentChunk();
        c1.setPage(1);
        List<ScoredChunk> chunks = List.of(new ScoredChunk(c1, 0.3));

        when(searchService.searchWithThreshold(2L, "skills?")).thenReturn(chunks);
        when(spendLimitService.isOverLimit(2L)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.ask(new AskRequest("skills?"), auth));

        assertEquals(429, ex.getStatusCode().value());
        verifyNoInteractions(answerService);
        verifyNoInteractions(usageService);
    }
}