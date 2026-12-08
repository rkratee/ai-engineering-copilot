package com.kratee.copilot.document;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    List<Document> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId);
    Optional<Document> findByIdAndOwnerId(UUID id, Long ownerId);
    List<Document> findTop10ByStatusOrderByCreatedAtAsc(DocumentStatus status);

    @Modifying
    @Transactional
    @Query("update Document d set d.status = :to where d.id = :id and d.status = :from")
    int claim(@Param("id") UUID id,
              @Param("from") DocumentStatus from,
              @Param("to") DocumentStatus to);

    @Modifying
    @Transactional
    @Query("update Document d set d.status = :to, d.processingStartedAt = :now "
            + "where d.id = :id and d.status = :from")
    int claimForProcessing(@Param("id") UUID id,
                           @Param("from") DocumentStatus from,
                           @Param("to") DocumentStatus to,
                           @Param("now") Instant now);

    @Modifying
    @Transactional
    @Query("update Document d set d.status = :to, d.processingStartedAt = null "
            + "where d.status = :from and d.processingStartedAt < :cutoff")
    int resetStuck(@Param("from") DocumentStatus from,
                   @Param("to") DocumentStatus to,
                   @Param("cutoff") Instant cutoff);
}