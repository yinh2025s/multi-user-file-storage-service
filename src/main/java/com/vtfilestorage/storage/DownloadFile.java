package com.vtfilestorage.storage;

import java.io.InputStream;

public record DownloadFile(StoredFile metadata, InputStream content) {
}
