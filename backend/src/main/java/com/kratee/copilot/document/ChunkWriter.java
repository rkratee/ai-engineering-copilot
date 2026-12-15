package com.kratee.copilot.document;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ChunkWriter {

    private final DocumentChunkRepository chunkRepository;

    public ChunkWriter(DocumentChunkRepository chunkRepository) {
        this.chunkRepository = chunkRepository;
    }

    @Transactional
    public void replaceChunks(UUID documentId, List<DocumentChunk> rows) {
        chunkRepository.deleteByDocumentId(documentId);
        chunkRepository.saveAll(rows);
    }
}