package com.vtfilestorage.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
        boolean enabled,
        int maxTextChars,
        int embeddingDimensions
) {
    public AiProperties {
        if (maxTextChars <= 0) {
            maxTextChars = 12_000;
        }
        if (embeddingDimensions <= 0) {
            embeddingDimensions = 64;
        }
    }
}
