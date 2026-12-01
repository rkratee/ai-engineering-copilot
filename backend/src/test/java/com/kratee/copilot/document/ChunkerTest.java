package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class ChunkerTest {

    private final Chunker chunker = new Chunker();

    private String words(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> "w" + i)
                .collect(Collectors.joining(" "));
    }

    @Test
    void shortPageGivesOneChunk() {
        List<Chunk> chunks = chunker.split(List.of(new PageText(1, words(10))));

        assertEquals(1, chunks.size());
        assertEquals(1, chunks.get(0).page());
    }

    @Test
    void sixHundredWordsGiveThreeChunks() {
        List<Chunk> chunks = chunker.split(List.of(new PageText(1, words(600))));

        assertEquals(3, chunks.size());
    }

    @Test
    void chunksOverlapByFiftyWords() {
        List<Chunk> chunks = chunker.split(List.of(new PageText(1, words(600))));

        String[] first = chunks.get(0).text().split(" ");
        String[] second = chunks.get(1).text().split(" ");

        assertEquals(
                Arrays.toString(Arrays.copyOfRange(first, 250, 300)),
                Arrays.toString(Arrays.copyOfRange(second, 0, 50)));
    }

    @Test
    void blankPageGivesNoChunks() {
        List<Chunk> chunks = chunker.split(List.of(new PageText(1, "   ")));

        assertTrue(chunks.isEmpty());
    }
}