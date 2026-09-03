package com.vtfilestorage.share;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record CreateShareLinkRequest(
        @Min(1) @Max(168) Integer expiresInHours
) {
}
