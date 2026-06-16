package com.vtfilestorage.storage;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FileResponseTest {

    @Test
    void mapsStoredFileToApiResponse() {
        UUID fileId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-06-07T12:00:00Z");

        StoredFile storedFile = new StoredFile(
                fileId,
                ownerId,
                "notes.txt",
                "text/plain",
                42,
                "file-storage",
                "files/%s/%s/notes.txt".formatted(ownerId, fileId),
                "a".repeat(64),
                createdAt
        );

        FileResponse response = FileResponse.from(storedFile);

        assertThat(response.id()).isEqualTo(fileId);
        assertThat(response.originalFilename()).isEqualTo("notes.txt");
        assertThat(response.contentType()).isEqualTo("text/plain");
        assertThat(response.sizeBytes()).isEqualTo(42);
        assertThat(response.sha256()).isEqualTo("a".repeat(64));
        assertThat(response.createdAt()).isEqualTo(createdAt);
    }
}
