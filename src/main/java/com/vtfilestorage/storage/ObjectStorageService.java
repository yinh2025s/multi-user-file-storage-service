package com.vtfilestorage.storage;

import java.io.InputStream;

public interface ObjectStorageService {

    void put(String bucket, String objectKey, InputStream content, long sizeBytes, String contentType);

    InputStream get(String bucket, String objectKey);
}
