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

    public DocumentWorker(DocumentRepository documents,
                          FileStorageService storage,
                          TextExtractor extractor) {
        this.documents = documents;
        this.storage = storage;
        this.extractor = extractor;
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
                log.info("Extracted {} pages from {}", pages.size(), doc.getFileName());
                documents.claim(doc.getId(), DocumentStatus.PROCESSING, DocumentStatus.READY);
            } catch (Exception e) {
                log.error("Extraction failed for {}", doc.getFileName(), e);
                documents.claim(doc.getId(), DocumentStatus.PROCESSING, DocumentStatus.FAILED);
            }
        }
    }
}