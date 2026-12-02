package com.kratee.copilot.document;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, UUID> {
    @Modifying
    @Transactional
    void deleteByDocumentId(UUID documentId);

    @Query(value = """
    select c.* from document_chunks c
    join documents d on d.id = c.document_id
    where d.owner_id = :ownerId
    order by c.embedding <=> cast(:question as vector)
    limit :k
    """, nativeQuery = true)
    List<DocumentChunk> findNearest(@Param("ownerId") Long ownerId,
                                    @Param("question") String question,
                                    @Param("k") int k);
    @Query(value = """
    select c.id as id, (c.embedding <=> cast(:question as vector)) as distance
    from document_chunks c
    join documents d on d.id = c.document_id
    where d.owner_id = :ownerId
    order by distance
    limit :k
    """, nativeQuery = true)
    List<ChunkHit> findNearestWithDistance(@Param("ownerId") Long ownerId,
                                           @Param("question") String question,
                                           @Param("k") int k);
}