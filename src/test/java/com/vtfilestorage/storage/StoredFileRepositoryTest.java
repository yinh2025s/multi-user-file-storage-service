package com.vtfilestorage.storage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class StoredFileRepositoryTest {

    @Autowired
    private StoredFileRepository repository;

    @Test
    void findsOnlyFilesOwnedByUserNewestFirst() {
        UUID ownerId = UUID.randomUUID();
        UUID otherOwnerId = UUID.randomUUID();

        StoredFile olderFile = file(ownerId, "older.txt", Instant.parse("2026-06-07T10:00:00Z"));
        StoredFile newerFile = file(ownerId, "newer.txt", Instant.parse("2026-06-07T11:00:00Z"));
        StoredFile otherUsersFile = file(otherOwnerId, "other.txt", Instant.parse("2026-06-07T12:00:00Z"));
        repository.saveAll(List.of(olderFile, newerFile, otherUsersFile));

        List<StoredFile> result = repository.findByOwnerIdOrderByCreatedAtDesc(ownerId);

        assertThat(result).extracting(StoredFile::getOriginalFilename)
                .containsExactly("newer.txt", "older.txt");
    }

    private StoredFile file(UUID ownerId, String filename, Instant createdAt) {
        UUID fileId = UUID.randomUUID();
        return new StoredFile(
                fileId,
                ownerId,
                filename,
                "text/plain",
                10,
                "file-storage",
                "files/%s/%s/%s".formatted(ownerId, fileId, filename),
                "b".repeat(64),
                createdAt
        );
    }
}
