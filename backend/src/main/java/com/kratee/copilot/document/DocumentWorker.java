package com.kratee.copilot.document;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DocumentWorker {

    private static final Logger log = LoggerFactory.getLogger(DocumentWorker.class);

    private final DocumentRepository documents;
    private final FileStorageService storage;
    private final TextExtractor extractor;
    private final Chunker chunker;
    private final DocumentChunkRepository chunkRepository;
    private final EmbeddingService embeddingService;

    public DocumentWorker(DocumentRepository documents,
                          FileStorageService storage,
                          TextExtractor extractor,
                          Chunker chunker,
                          DocumentChunkRepository chunkRepository,
                          EmbeddingService embeddingService) {
        this.documents = documents;
        this.storage = storage;
        this.extractor = extractor;
        this.chunker = chunker;
        this.chunkRepository = chunkRepository;
        this.embeddingService = embeddingService;
    }

    @Scheduled(fixedDelay = 5000)
    public void processWaitingDocuments() {
        List<Document> waiting =
                documents.findTop10ByStatusOrderByCreatedAtAsc(DocumentStatus.UPLOADED);

        for (Document doc : waiting) {
            int claimed = documents.claim(
                    doc.getId(), DocumentStatus.UPLOADED, DocumentStatus.PROCESSING);
            if (claimed == 0) {
                continue; // another worker took it
            }
            try {
                List<PageText> pages =
                        extractor.extract(storage.pathOf(doc.getId()), doc.getFileName());
                List<Chunk> chunks = chunker.split(pages);

                List<DocumentChunk> rows = chunks.stream()
                        .map(c -> new DocumentChunk(null, doc.getId(), c.index(), c.page(), c.text(), embeddingService.embed(c.text())))
                        .toList();
                chunkRepository.deleteByDocumentId(doc.getId());
                chunkRepository.saveAll(rows);

                log.info("Saved {} chunks from {}", rows.size(), doc.getFileName());
                documents.claim(doc.getId(), DocumentStatus.PROCESSING, DocumentStatus.READY);
            } catch (Exception e) {
                log.error("Extraction failed for {}", doc.getFileName(), e);
                documents.claim(doc.getId(), DocumentStatus.PROCESSING, DocumentStatus.FAILED);
            }
        }
    }
}