# Architecture

## High-Level Design

```text
Client
  |
  | HTTP multipart upload / JSON metadata / file download
  v
Spring Boot API
  |
  | metadata queries
  v
PostgreSQL
  |
  | object key
  v
MinIO / S3-compatible object storage

Redis is included in local infrastructure for future rate limiting.
```

## Main Components

| Component | Responsibility |
| --- | --- |
| `FileController` | Defines REST endpoints for upload, list, and download |
| `FileStorageService` | Coordinates validation, object storage, SHA-256 hashing, and metadata persistence |
| `StoredFileRepository` | Reads and writes file metadata in PostgreSQL |
| `MinioClient` | Stores and retrieves file bytes from MinIO |
| `GlobalExceptionHandler` | Converts application exceptions into consistent JSON API errors |
| Flyway | Applies database schema migrations |
| Docker Compose | Runs PostgreSQL, Redis, and MinIO locally |

## Upload Flow

```text
1. Client sends multipart file with X-User-Id.
2. Controller parses the user id and file.
3. Service validates file is not empty.
4. Service cleans the filename.
5. Service creates an object key:
   files/{ownerId}/{fileId}/{filename}
6. Service streams file bytes to MinIO.
7. While streaming, service computes SHA-256.
8. Service saves metadata row in PostgreSQL.
9. API returns file metadata.
```

## List Flow

```text
1. Client sends X-User-Id.
2. Controller asks service for files owned by that user.
3. Repository queries by owner id ordered by created_at descending.
4. API returns metadata only, not file bytes.
```

## Download Flow

```text
1. Client requests /api/v1/files/{fileId}/download with X-User-Id.
2. Service queries by file id and owner id.
3. If no row is found, return 404.
4. If row exists, service fetches object bytes from MinIO.
5. API streams the file back with download headers.
```

## Why Not Store Files In PostgreSQL?

PostgreSQL can store binary data, but that is not the right default for a file storage service.

Reasons:

- Large binary data can make backups, replication, and database performance harder.
- Object storage is designed for file bytes and large payloads.
- PostgreSQL is better used for metadata, ownership, indexes, and transactions.
- This mirrors common production architecture.

## Current Limitations

- `X-User-Id` is trusted and not secure.
- Upload is single-request multipart only.
- No share links yet.
- No deduplication yet.
- Redis is wired as infrastructure but not used yet.
- Tests are basic unit/repository tests, not full integration tests with Docker/Testcontainers.

## Future Architecture Changes

### Authentication

Add Spring Security:

```text
email + password -> JWT -> authenticated user id -> file ownership checks
```

The service layer should continue using an owner id, but that owner id should come from the security context instead of a request header.

### Share Links

Add a `share_links` table and token-based download endpoint:

```text
GET /api/v1/shares/{token}/download
```

### Chunked Upload

Add upload sessions:

```text
POST /uploads
PUT /uploads/{uploadId}/parts/{partNumber}
POST /uploads/{uploadId}/complete
```

### Deduplication

Move object storage identity into a separate `file_blobs` table keyed by SHA-256. Multiple user-visible files can point to the same blob when content is identical.

### Rate Limiting

Use Redis counters with expiration windows, for example:

```text
rate-limit:{userId}:{minute}
```
