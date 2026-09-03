package com.vtfilestorage.storage;

import com.vtfilestorage.security.AuthenticatedUser;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileStorageService fileStorageService;

    public FileController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FileResponse upload(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestPart("file") MultipartFile file
    ) {
        return FileResponse.from(fileStorageService.upload(currentUser.id(), file));
    }

    @GetMapping
    public List<FileResponse> list(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return fileStorageService.listFiles(currentUser.id()).stream()
                .map(FileResponse::from)
                .toList();
    }

    @GetMapping("/{fileId}/download")
    public ResponseEntity<InputStreamResource> download(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID fileId
    ) {
        DownloadFile file = fileStorageService.download(currentUser.id(), fileId);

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
