package com.kratee.copilot.document;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class SearchService {

    private static final int TOP_K = 5;
    private static final double MAX_DISTANCE = 0.45;

    private final EmbeddingService embeddingService;
    private final DocumentChunkRepository chunkRepository;

    public SearchService(EmbeddingService embeddingService,
                         DocumentChunkRepository chunkRepository) {
        this.embeddingService = embeddingService;
        this.chunkRepository = chunkRepository;
    }

    public List<DocumentChunk> search(Long ownerId, String question) {
        float[] vector = embeddingService.embed(question);
        String asText = Arrays.toString(vector);
        return chunkRepository.findNearest(ownerId, asText, TOP_K);
    }

    public List<ScoredChunk> searchWithThreshold(Long ownerId, String question){
        float[] result = embeddingService.embed(question);
        String asText = Arrays.toString(result);
        List<ChunkHit> hits = chunkRepository.findNearestWithDistance(ownerId, asText, TOP_K);
        List<ScoredChunk> found = new ArrayList<>();
        for (ChunkHit hit : hits) {
            if (hit.getDistance() <= MAX_DISTANCE) {
                DocumentChunk chunk = chunkRepository.findById(hit.getId()).orElseThrow();
                found.add(new ScoredChunk(chunk, hit.getDistance()));
            }
        }
        return found;
    }

    // Used by the eval: top chunks with their distance, no cutoff applied
    public List<ScoredChunk> searchScored(Long ownerId, String question) {
        float[] vector = embeddingService.embed(question);
        String asText = Arrays.toString(vector);
        List<ChunkHit> hits = chunkRepository.findNearestWithDistance(ownerId, asText, TOP_K);
        List<ScoredChunk> all = new ArrayList<>();
        for (ChunkHit hit : hits) {
            DocumentChunk chunk = chunkRepository.findById(hit.getId()).orElseThrow();
            all.add(new ScoredChunk(chunk, hit.getDistance()));
        }
        return all;
    }
}