package com.vtfilestorage.ai;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FileAiIndexRepository extends JpaRepository<FileAiIndex, UUID> {

    Optional<FileAiIndex> findByFileIdAndOwnerId(UUID fileId, UUID ownerId);

    List<FileAiIndex> findByOwnerIdAndStatus(UUID ownerId, FileAiIndexStatus status);
}
