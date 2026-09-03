package com.vtfilestorage.ai;

import java.util.List;
import java.util.UUID;

public record FileSearchResultResponse(
        UUID fileId,
        String originalFilename,
        String summary,
        List<String> tags,
        double score
) {
}
