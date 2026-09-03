package com.vtfilestorage.ai;

import com.vtfilestorage.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/files")
public class FileAiController {

    private final FileAiIndexingService indexingService;

    public FileAiController(FileAiIndexingService indexingService) {
        this.indexingService = indexingService;
    }

    @GetMapping("/{fileId}/insights")
    public FileInsightResponse insight(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID fileId
    ) {
        return indexingService.insight(currentUser.id(), fileId);
    }

    @GetMapping("/search")
    public List<FileSearchResultResponse> search(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam("q") String query,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return indexingService.search(currentUser.id(), query, limit);
    }
}
