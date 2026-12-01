package com.kratee.copilot.document;

import java.util.UUID;

import jakarta.persistence.*;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "document_chunks",
        indexes = @Index(name = "idx_chunks_document_id", columnList = "document_id"))
public class DocumentChunk {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Column(nullable = false)
    private int chunkIndex;

    @Column(nullable = false)
    private int page;

    @Column(nullable = false, columnDefinition = "text")
    private String text;

    @Column(columnDefinition = "vector(768)")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VECTOR)
    @org.hibernate.annotations.Array(length = 768)
    private float[] embedding;
}