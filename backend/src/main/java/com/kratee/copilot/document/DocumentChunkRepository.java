package com.kratee.copilot.document;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, UUID> {
    @Modifying
    @Transactional
    void deleteByDocumentId(UUID documentId);
}