package com.vtfilestorage.auth;

import java.util.UUID;

public record AuthResponse(
        UUID userId,
        String email,
        String tokenType,
        String accessToken
) {
}
