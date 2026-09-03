package com.vtfilestorage.share;

import com.vtfilestorage.storage.DownloadFile;
import com.vtfilestorage.storage.FileNotFoundException;
import com.vtfilestorage.storage.FileStorageService;
import com.vtfilestorage.storage.StoredFile;
import com.vtfilestorage.storage.StoredFileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class ShareLinkService {

    private static final int TOKEN_BYTES = 32;
    private static final int DEFAULT_EXPIRES_IN_HOURS = 24;

    private final ShareLinkRepository shareLinkRepository;
    private final StoredFileRepository fileRepository;
    private final FileStorageService fileStorageService;
    private final SecureRandom secureRandom = new SecureRandom();

    public ShareLinkService(
            ShareLinkRepository shareLinkRepository,
            StoredFileRepository fileRepository,
            FileStorageService fileStorageService
    ) {
        this.shareLinkRepository = shareLinkRepository;
        this.fileRepository = fileRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public ShareLinkResponse createShareLink(UUID ownerId, UUID fileId, CreateShareLinkRequest request) {
        StoredFile file = fileRepository.findByIdAndOwnerId(fileId, ownerId)
                .orElseThrow(() -> new FileNotFoundException("File not found."));

        Instant now = Instant.now();
        String token = generateToken();
        ShareLink shareLink = new ShareLink(
                UUID.randomUUID(),
                file.getId(),
                ownerId,
                sha256(token),
                now.plus(Duration.ofHours(expiresInHours(request))),
                null,
                now
        );

        ShareLink saved = shareLinkRepository.save(shareLink);
        return new ShareLinkResponse(saved.getId(), saved.getFileId(), token, saved.getExpiresAt(), saved.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public DownloadFile downloadByToken(String token) {
        ShareLink shareLink = shareLinkRepository.findByTokenHash(sha256(token))
                .filter(link -> link.isActive(Instant.now()))
                .orElseThrow(() -> new ShareLinkNotFoundException("Share link not found."));

        return fileStorageService.downloadWithoutOwnerCheck(shareLink.getFileId());
    }

    private int expiresInHours(CreateShareLinkRequest request) {
        if (request == null || request.expiresInHours() == null) {
            return DEFAULT_EXPIRES_IN_HOURS;
        }
        return request.expiresInHours();
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to hash share token.", e);
        }
    }
}
