package com.vtfilestorage.storage;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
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
            @RequestHeader("X-User-Id") UUID ownerId,
            @RequestPart("file") MultipartFile file
    ) {
        return FileResponse.from(fileStorageService.upload(ownerId, file));
    }

    @GetMapping
    public List<FileResponse> list(@RequestHeader("X-User-Id") UUID ownerId) {
        return fileStorageService.listFiles(ownerId).stream()
                .map(FileResponse::from)
                .toList();
    }

    @GetMapping("/{fileId}/download")
    public ResponseEntity<InputStreamResource> download(
            @RequestHeader("X-User-Id") UUID ownerId,
            @PathVariable UUID fileId
    ) {
        DownloadFile file = fileStorageService.download(ownerId, fileId);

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
