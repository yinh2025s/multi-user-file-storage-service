package com.vtfilestorage.share;

import com.vtfilestorage.security.AuthenticatedUser;
import com.vtfilestorage.storage.DownloadFile;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ShareController {

    private final ShareLinkService shareLinkService;

    public ShareController(ShareLinkService shareLinkService) {
        this.shareLinkService = shareLinkService;
    }

    @PostMapping("/files/{fileId}/shares")
    public ShareLinkResponse createShareLink(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID fileId,
            @Valid @RequestBody(required = false) CreateShareLinkRequest request
    ) {
        return shareLinkService.createShareLink(currentUser.id(), fileId, request);
    }

    @GetMapping("/shares/{token}/download")
    public ResponseEntity<InputStreamResource> downloadSharedFile(@PathVariable String token) {
        DownloadFile file = shareLinkService.downloadByToken(token);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.metadata().getContentType()))
                .contentLength(file.metadata().getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.metadata().getOriginalFilename())
                        .build()
                        .toString())
                .body(new InputStreamResource(file.content()));
    }
}
