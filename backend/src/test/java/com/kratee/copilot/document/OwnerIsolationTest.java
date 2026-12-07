package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class OwnerIsolationTest {

    @Autowired DocumentRepository documentRepository;
    @Autowired DocumentChunkRepository chunkRepository;

    private UUID docA;
    private UUID docB;

    @AfterEach
    void cleanUp() {
        chunkRepository.deleteByDocumentId(docA);
        chunkRepository.deleteByDocumentId(docB);
        documentRepository.deleteById(docA);
        documentRepository.deleteById(docB);
    }

    @Test
    void searchNeverReturnsAnotherOwnersChunks() {
        docA = saveDocument(9001L);
        docB = saveDocument(9002L);
        UUID chunkA = saveChunk(docA, 0.1f);
        saveChunk(docB, 0.1f);

        String question = vectorText(0.1f);
        List<ChunkHit> hits = chunkRepository.findNearestWithDistance(9001L, question, 5);

        assertEquals(1, hits.size());
        assertEquals(chunkA, hits.get(0).getId());
    }

    private UUID saveDocument(Long ownerId) {
        Document d = new Document();
        d.setOwnerId(ownerId);
        d.setFileName("test.pdf");
        return documentRepository.save(d).getId();
    }

    private UUID saveChunk(UUID documentId, float value) {
        float[] v = new float[768];
        Arrays.fill(v, value);
        DocumentChunk c = new DocumentChunk();
        c.setDocumentId(documentId);
        c.setChunkIndex(0);
        c.setPage(1);
        c.setText("test text");
        c.setEmbedding(v);
        return chunkRepository.save(c).getId();
    }

    private String vectorText(float value) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < 768; i++) {
            if (i > 0) sb.append(",");
            sb.append(value);
        }
        return sb.append("]").toString();
    }
}