package com.vtfilestorage.storage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StoredFileRepository extends JpaRepository<StoredFile, UUID> {

    List<StoredFile> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    Optional<StoredFile> findByIdAndOwnerId(UUID id, UUID ownerId);
}
