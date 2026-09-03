package com.vtfilestorage.storage;

import com.vtfilestorage.ai.FileUploadedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    private final ObjectStorageService objectStorageService;
    private final StorageProperties storageProperties;
    private final StoredFileRepository fileRepository;
    private final ApplicationEventPublisher eventPublisher;

    public FileStorageService(
            ObjectStorageService objectStorageService,
            StorageProperties storageProperties,
            StoredFileRepository fileRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.objectStorageService = objectStorageService;
        this.storageProperties = storageProperties;
        this.fileRepository = fileRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public StoredFile upload(UUID ownerId, MultipartFile multipartFile) {
        if (multipartFile.isEmpty()) {
            throw new FileStorageException("Cannot upload an empty file.");
        }

        UUID fileId = UUID.randomUUID();
        String filename = cleanFilename(multipartFile.getOriginalFilename());
        String contentType = contentTypeOrDefault(multipartFile.getContentType());
        String objectKey = "files/%s/%s/%s".formatted(ownerId, fileId, filename);

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            DigestInputStream digestInputStream = new DigestInputStream(multipartFile.getInputStream(), digest);

            objectStorageService.put(
                    storageProperties.bucket(),
                    objectKey,
                    digestInputStream,
                    multipartFile.getSize(),
                    contentType
            );

            String sha256 = HexFormat.of().formatHex(digest.digest());
            StoredFile storedFile = new StoredFile(
                    fileId,
                    ownerId,
                    filename,
                    contentType,
                    multipartFile.getSize(),
                    storageProperties.bucket(),
                    objectKey,
                    sha256,
                    Instant.now()
            );

            StoredFile savedFile = fileRepository.save(storedFile);
            eventPublisher.publishEvent(new FileUploadedEvent(savedFile.getId()));
            return savedFile;
        } catch (NoSuchAlgorithmException e) {
            throw new FileStorageException("SHA-256 is not available on this JVM.", e);
        } catch (Exception e) {
            throw new FileStorageException("Failed to upload file.", e);
        }
    }

    @Transactional(readOnly = true)
    public List<StoredFile> listFiles(UUID ownerId) {
        return fileRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    @Transactional(readOnly = true)
    public DownloadFile download(UUID ownerId, UUID fileId) {
        StoredFile metadata = fileRepository.findByIdAndOwnerId(fileId, ownerId)
                .orElseThrow(() -> new FileNotFoundException("File not found."));

        return downloadStoredFile(metadata);
    }

    @Transactional(readOnly = true)
    public DownloadFile downloadWithoutOwnerCheck(UUID fileId) {
        StoredFile metadata = fileRepository.findById(fileId)
                .orElseThrow(() -> new FileNotFoundException("File not found."));

        return downloadStoredFile(metadata);
    }

    private DownloadFile downloadStoredFile(StoredFile metadata) {
        try {
            var object = objectStorageService.get(metadata.getBucketName(), metadata.getObjectKey());
            return new DownloadFile(metadata, object);
        } catch (Exception e) {
            throw new FileStorageException("Failed to download file.", e);
        }
    }

    private String cleanFilename(String originalFilename) {
        String cleaned = StringUtils.cleanPath(originalFilename == null ? "unnamed-file" : originalFilename);
        if (cleaned.contains("..")) {
            throw new FileStorageException("Invalid filename.");
        }
        return cleaned.isBlank() ? "unnamed-file" : cleaned;
    }

    private String contentTypeOrDefault(String contentType) {
        return StringUtils.hasText(contentType) ? contentType : DEFAULT_CONTENT_TYPE;
    }
}
