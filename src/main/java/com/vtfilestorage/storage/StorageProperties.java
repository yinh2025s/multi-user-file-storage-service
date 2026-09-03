package com.vtfilestorage.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        Provider provider,
        String endpoint,
        String accessKey,
        String secretKey,
        String bucket,
        String region
) {
    public enum Provider {
        MINIO,
        AWS_S3
    }
}
