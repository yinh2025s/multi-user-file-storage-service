package com.vtfilestorage.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vtfilestorage.security.AuthenticatedUser;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class RateLimitFilterTest {

    private final RateLimitProperties properties = new RateLimitProperties(
            true,
            new RateLimitProperties.Rule(10, Duration.ofMinutes(1)),
            new RateLimitProperties.Rule(60, Duration.ofMinutes(1))
    );
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final RateLimitFilter filter = new RateLimitFilter(
            properties,
            rateLimitService,
            new ObjectMapper().findAndRegisterModules()
    );

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rateLimitsAuthenticatedUploads() throws Exception {
        UUID userId = authenticateUser();

        filter.doFilter(request("POST", "/api/v1/files"), new MockHttpServletResponse(), new MockFilterChain());

        verify(rateLimitService).check("upload", userId, properties.upload());
    }

    @Test
    void doesNotRateLimitListRequests() throws Exception {
        UUID userId = authenticateUser();

        filter.doFilter(request("GET", "/api/v1/files"), new MockHttpServletResponse(), new MockFilterChain());

        verify(rateLimitService, never()).check("upload", userId, properties.upload());
        verify(rateLimitService, never()).check("download", userId, properties.download());
    }

    @Test
    void writesTooManyRequestsWhenLimitIsExceeded() throws ServletException, IOException {
        UUID userId = authenticateUser();
        doThrow(new RateLimitExceededException("Too many upload requests. Please try again later."))
                .when(rateLimitService)
                .check("upload", userId, properties.upload());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("POST", "/api/v1/files"), response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getContentAsString()).contains("Too many upload requests.");
    }

    private UUID authenticateUser() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser user = new AuthenticatedUser(userId, "student@example.com");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null)
        );
        return userId;
    }

    private MockHttpServletRequest request(String method, String path) {
        return new MockHttpServletRequest(method, path);
    }
}
