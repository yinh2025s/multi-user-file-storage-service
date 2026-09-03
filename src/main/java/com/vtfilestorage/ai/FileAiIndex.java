package com.vtfilestorage.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "file_ai_indexes")
public class FileAiIndex {

    @Id
    @Column(name = "file_id")
    private UUID fileId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private FileAiIndexStatus status;

    @Column(name = "summary", length = 1000)
    private String summary;

    @Column(name = "tags", length = 1000)
    private String tags;

    @Column(name = "extracted_text", columnDefinition = "TEXT")
    private String extractedText;

    @Column(name = "embedding", columnDefinition = "TEXT")
    private String embedding;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "indexed_at")
    private Instant indexedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FileAiIndex() {
    }

    public FileAiIndex(UUID fileId, UUID ownerId, Instant now) {
        this.fileId = fileId;
        this.ownerId = ownerId;
        this.status = FileAiIndexStatus.PENDING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markIndexed(String extractedText, String summary, String tags, String embedding, Instant now) {
        this.status = FileAiIndexStatus.INDEXED;
        this.extractedText = extractedText;
        this.summary = summary;
        this.tags = tags;
        this.embedding = embedding;
        this.errorMessage = null;
        this.indexedAt = now;
        this.updatedAt = now;
    }

    public void markSkipped(String reason, Instant now) {
        this.status = FileAiIndexStatus.SKIPPED;
        this.errorMessage = reason;
        this.indexedAt = now;
        this.updatedAt = now;
    }

    public void markFailed(String errorMessage, Instant now) {
        this.status = FileAiIndexStatus.FAILED;
        this.errorMessage = errorMessage;
        this.indexedAt = now;
        this.updatedAt = now;
    }

    public UUID getFileId() {
        return fileId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public FileAiIndexStatus getStatus() {
        return status;
    }

    public String getSummary() {
        return summary;
    }

    public String getTags() {
        return tags;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public String getEmbedding() {
        return embedding;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getIndexedAt() {
        return indexedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
