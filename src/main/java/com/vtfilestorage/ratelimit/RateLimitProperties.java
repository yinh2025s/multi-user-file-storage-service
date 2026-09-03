package com.vtfilestorage.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        Rule upload,
        Rule download
) {
    public record Rule(int limit, Duration window) {
    }
}
