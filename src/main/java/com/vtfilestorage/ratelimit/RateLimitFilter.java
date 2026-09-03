package com.vtfilestorage.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vtfilestorage.api.ApiError;
import com.vtfilestorage.security.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitProperties properties;
    private final RateLimitService rateLimitService;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(
            RateLimitProperties properties,
            RateLimitService rateLimitService,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.rateLimitService = rateLimitService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            if (properties.enabled()) {
                currentUser().ifPresent(user -> applyLimit(request, user));
            }
        } catch (RateLimitExceededException e) {
            writeTooManyRequests(response, request, e.getMessage());
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void applyLimit(HttpServletRequest request, AuthenticatedUser user) {
        String method = request.getMethod();
        String path = request.getRequestURI();

        if ("POST".equals(method) && "/api/v1/files".equals(path)) {
            rateLimitService.check("upload", user.id(), properties.upload());
        } else if ("GET".equals(method) && path.startsWith("/api/v1/files/") && path.endsWith("/download")) {
            rateLimitService.check("download", user.id(), properties.download());
        }
    }

    private Optional<AuthenticatedUser> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            return Optional.empty();
        }
        return Optional.of(user);
    }

    private void writeTooManyRequests(
            HttpServletResponse response,
            HttpServletRequest request,
            String message
    ) throws IOException {
        ApiError error = new ApiError(
                Instant.now(),
                HttpStatus.TOO_MANY_REQUESTS.value(),
                HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                message,
                request.getRequestURI()
        );
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}
