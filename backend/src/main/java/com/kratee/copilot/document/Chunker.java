package com.kratee.copilot.document;

import java.util.*;

import org.springframework.stereotype.Component;

@Component
public class Chunker {

    private static final int CHUNK_WORDS = 300;
    private static final int OVERLAP_WORDS = 50;

    public List<Chunk> split(List<PageText> pages) {
        List<Chunk> chunks = new ArrayList<>();
        int index = 0;
        for (PageText page : pages) {
            if (page.text().isBlank()) {
                continue;
            }
            String[] words = page.text().split("\\s+");
            int start = 0;
            while(start < words.length){
                int end = Math.min(start + CHUNK_WORDS, words.length);
                String text = String.join(" ", Arrays.copyOfRange(words, start, end));
                chunks.add(new Chunk(page.page(), index, text));
                index++;
                if(end == words.length) break;
                start += CHUNK_WORDS - OVERLAP_WORDS;
            }
        }
        return chunks;
    }
}