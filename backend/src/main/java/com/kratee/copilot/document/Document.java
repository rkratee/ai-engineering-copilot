package com.kratee.copilot.document;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "documents",
        indexes = @Index(name = "idx_documents_owner_id", columnList = "owner_id"))
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private Long ownerId;

    @Column(nullable = false)
    private String fileName;

    private String contentType;

    private long sizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentStatus status = DocumentStatus.UPLOADED;

    private Instant createdAt = Instant.now();

    private Instant processingStartedAt;
}