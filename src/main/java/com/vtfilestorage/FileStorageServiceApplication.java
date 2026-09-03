package com.vtfilestorage;

import com.vtfilestorage.ai.AiProperties;
import com.vtfilestorage.storage.StorageProperties;
import com.vtfilestorage.ratelimit.RateLimitProperties;
import com.vtfilestorage.security.SecurityProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        StorageProperties.class,
        SecurityProperties.class,
        RateLimitProperties.class,
        AiProperties.class
})
public class FileStorageServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FileStorageServiceApplication.class, args);
    }
}
