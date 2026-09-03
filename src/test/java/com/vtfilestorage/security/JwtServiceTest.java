package com.vtfilestorage.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            new SecurityProperties("test-only-change-this-secret-before-deployment-32-bytes-min", Duration.ofHours(1)),
            new ObjectMapper()
    );

    @Test
    void authenticatesSignedToken() {
        UUID userId = UUID.randomUUID();

        String token = jwtService.createToken(userId, "student@example.com");

        assertThat(jwtService.authenticate(token))
                .hasValue(new AuthenticatedUser(userId, "student@example.com"));
    }

    @Test
    void rejectsTamperedToken() {
        UUID userId = UUID.randomUUID();
        String token = jwtService.createToken(userId, "student@example.com");
        String tamperedToken = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        assertThat(jwtService.authenticate(tamperedToken)).isEmpty();
    }
}
