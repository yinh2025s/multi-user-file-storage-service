package com.vtfilestorage.storage;

import java.time.Instant;
import java.util.UUID;

public record FileResponse(
        UUID id,
        String originalFilename,
        String contentType,
        long sizeBytes,
        String sha256,
        Instant createdAt
) {
    public static FileResponse from(StoredFile file) {
        return new FileResponse(
                file.getId(),
                file.getOriginalFilename(),
                file.getContentType(),
                file.getSizeBytes(),
                file.getSha256(),
                file.getCreatedAt()
        );
    }
}
