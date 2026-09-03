package com.vtfilestorage.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.InputStream;

@Service
@ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "aws-s3")
public class AwsS3ObjectStorageService implements ObjectStorageService {

    private final S3Client s3Client;

    public AwsS3ObjectStorageService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public void put(String bucket, String objectKey, InputStream content, long sizeBytes, String contentType) {
        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .contentType(contentType)
                    .build();

            s3Client.putObject(request, RequestBody.fromInputStream(content, sizeBytes));
        } catch (Exception e) {
            throw new FileStorageException("Failed to store object.", e);
        }
    }

    @Override
    public InputStream get(String bucket, String objectKey) {
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();

            return s3Client.getObject(request);
        } catch (Exception e) {
            throw new FileStorageException("Failed to retrieve object.", e);
        }
    }
}
