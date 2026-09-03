package com.vtfilestorage.ai;

import com.vtfilestorage.storage.StoredFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record FileInsightResponse(
        UUID fileId,
        String originalFilename,
        FileAiIndexStatus status,
        String summary,
        List<String> tags,
        String errorMessage,
        Instant indexedAt
) {
    static FileInsightResponse pending(StoredFile file) {
        return new FileInsightResponse(
                file.getId(),
                file.getOriginalFilename(),
                FileAiIndexStatus.PENDING,
                null,
                List.of(),
                null,
                null
        );
    }

    static FileInsightResponse from(StoredFile file, FileAiIndex index) {
        return new FileInsightResponse(
                file.getId(),
                file.getOriginalFilename(),
                index.getStatus(),
                index.getSummary(),
                FileAiIndexingService.decodeTags(index.getTags()),
                index.getErrorMessage(),
                index.getIndexedAt()
        );
    }
}
