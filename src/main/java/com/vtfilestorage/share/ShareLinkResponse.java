package com.vtfilestorage.share;

import java.time.Instant;
import java.util.UUID;

public record ShareLinkResponse(
        UUID id,
        UUID fileId,
        String token,
        Instant expiresAt,
        Instant createdAt
) {
}
