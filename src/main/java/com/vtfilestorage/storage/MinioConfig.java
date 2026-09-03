package com.vtfilestorage.storage;

import io.minio.MinioClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
@ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "minio", matchIfMissing = true)
public class MinioConfig {

    @Bean
    MinioClient minioClient(StorageProperties properties) {
        return MinioClient.builder()
                .endpoint(StringUtils.hasText(properties.endpoint()) ? properties.endpoint() : "http://localhost:9000")
                .credentials(properties.accessKey(), properties.secretKey())
                .build();
    }
}
