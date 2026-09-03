# Architecture

## High-Level Design

```text
Client
  |
  | JSON auth / HTTP multipart upload / JSON metadata / file download
  v
Spring Boot API
  |
  | authenticated user id from JWT
  v
Spring Security
  |
  | rate limit checks
  v
Redis
  |
  | metadata queries
  v
PostgreSQL
  |
  | after upload commit: file id event
  v
Async AI Index Worker
  |
  | fetch object bytes / extract text / summarize / embed
  v
file_ai_indexes in PostgreSQL

File download path:
PostgreSQL
  |
  | object key
  v
MinIO / S3-compatible object storage

Redis stores short-lived rate-limit counters for protected upload and download endpoints.
Object storage is behind an `ObjectStorageService` interface, so the service can use MinIO for local/demo runs and AWS S3 for production.
AI indexing runs after the upload transaction commits, so the synchronous upload path does not wait for summarization or search indexing.
```

## Main Components

| Component | Responsibility |
| --- | --- |
| `AuthController` | Defines REST endpoints for registration and login |
| `AuthService` | Normalizes email, hashes passwords, validates credentials, and issues JWTs |
| `JwtAuthenticationFilter` | Verifies bearer tokens before protected controllers run |
| `JwtService` | Creates and validates HS256 JWTs |
| `RateLimitFilter` | Applies per-user upload and download rate limits after JWT authentication |
| `RateLimitService` | Uses Redis Lua scripting to increment counters and set TTL atomically |
| `ShareController` | Defines endpoints for creating share links and downloading shared files |
| `ShareLinkService` | Creates random share tokens, stores token hashes, checks expiration, and resolves shared downloads |
| `ShareLinkRepository` | Reads and writes share link records in PostgreSQL |
| `UserRepository` | Reads and writes user accounts in PostgreSQL |
| `FileController` | Defines REST endpoints for upload, list, and download |
| `FileStorageService` | Coordinates validation, object storage, SHA-256 hashing, and metadata persistence |
| `StoredFileRepository` | Reads and writes file metadata in PostgreSQL |
| `ObjectStorageService` | Storage boundary used by file business logic |
| `MinioObjectStorageService` | Stores and retrieves file bytes from MinIO |
| `AwsS3ObjectStorageService` | Stores and retrieves file bytes from AWS S3 |
| `FileAiIndexingListener` | Receives committed file-upload events and starts async indexing work |
| `FileAiIndexingService` | Extracts text, generates summaries/tags/vectors, and serves owner-scoped search |
| `DocumentTextExtractor` | Reads bounded text from supported text-like files |
| `DocumentAnalyzer` | AI/provider boundary for summary, tags, and embeddings |
| `LocalDocumentAnalyzer` | Deterministic local analyzer used when no external AI API key is required |
| `FileAiController` | Defines endpoints for file insights and indexed file search |
| `FileAiIndexRepository` | Reads and writes AI index records in PostgreSQL |
| `GlobalExceptionHandler` | Converts application exceptions into consistent JSON API errors |
| Flyway | Applies database schema migrations |
| Docker Compose | Runs the API, PostgreSQL, Redis, and MinIO as a deployable stack |

## Authentication Flow

```text
1. Client registers with email and password.
2. Service normalizes the email address.
3. Service hashes the password with BCrypt.
4. Service saves the user row in PostgreSQL.
5. Service returns a signed JWT.
6. Future requests send Authorization: Bearer <token>.
7. JwtAuthenticationFilter validates the token signature and expiration.
8. The filter stores the authenticated user id in the Spring Security context.
9. Protected controllers use that authenticated user id instead of trusting a request header.
```

## Rate Limit Flow

```text
1. Client sends an authenticated upload or download request.
2. JwtAuthenticationFilter validates the JWT and stores the authenticated user.
3. RateLimitFilter detects whether the request is upload or download.
4. RateLimitService executes a Redis Lua script:
   INCR rate-limit:{action}:{userId}
   PEXPIRE the key when it is first created
5. If the counter is over the configured limit, API returns 429.
6. Otherwise the request continues to the file controller.
```

## Share Link Flow

```text
Create share link:

1. Authenticated client requests POST /api/v1/files/{fileId}/shares.
2. Service verifies the file belongs to the authenticated user with file id + owner id.
3. Service generates a 256-bit random URL-safe token.
4. Service stores only SHA-256(token), file id, owner id, and expiration time in PostgreSQL.
5. API returns the raw token once.

Download shared file:

1. Public client requests GET /api/v1/shares/{token}/download.
2. Service hashes the provided token and looks up the share link by token_hash.
3. Service rejects missing, expired, or revoked links with 404.
4. If active, service resolves the target file and streams bytes from MinIO.
```

## Upload Flow

```text
1. Client sends multipart file with Authorization: Bearer <token>.
2. Security filter validates JWT and extracts the authenticated user id.
3. Controller parses the multipart file and reads the authenticated user.
4. Service validates file is not empty.
5. Service cleans the filename.
6. Service creates an object key:
   files/{ownerId}/{fileId}/{filename}
7. Service streams file bytes to MinIO.
8. While streaming, service computes SHA-256.
9. Service saves metadata row in PostgreSQL.
10. Service publishes a file-uploaded event after metadata persistence.
11. API returns file metadata without waiting for AI indexing.
12. After the database transaction commits, an async worker indexes supported text-like files.
```

## List Flow

```text
1. Client sends Authorization: Bearer <token>.
2. Security filter validates JWT and extracts the authenticated user id.
3. Controller asks service for files owned by that user.
4. Repository queries by owner id ordered by created_at descending.
5. API returns metadata only, not file bytes.
```

## Download Flow

```text
1. Client requests /api/v1/files/{fileId}/download with Authorization: Bearer <token>.
2. Security filter validates JWT and extracts the authenticated user id.
3. Service queries by file id and owner id.
4. If no row is found, return 404.
5. If row exists, service fetches object bytes from MinIO.
6. API streams the file back with download headers.
```

## AI Indexing Flow

```text
1. Client uploads a text-like file with Authorization: Bearer <token>.
2. The normal upload flow stores bytes in object storage and metadata in PostgreSQL.
3. FileStorageService publishes FileUploadedEvent with the stored file id.
4. FileAiIndexingListener handles the event only after the upload transaction commits.
5. The listener runs on a bounded async executor.
6. FileAiIndexingService loads the file metadata by id.
7. The service fetches bytes through ObjectStorageService, so the same logic works with MinIO or AWS S3.
8. DocumentTextExtractor accepts text-like files and clips extraction to a configured max character count.
9. DocumentAnalyzer generates a summary, tags, and vector representation.
10. FileAiIndexingService saves the derived data in file_ai_indexes.
```

Important design choices:

- Upload latency stays low because the client does not wait for indexing.
- The event is handled after commit, so the worker never indexes a file row that later rolls back.
- The async executor is bounded, so many uploads do not create unbounded threads.
- Insights and search still query by authenticated `owner_id`, preserving the same access-control model as download.
- The analyzer is behind an interface. The current local analyzer keeps the demo keyless and reproducible; a hosted LLM/embedding provider can be added later.

## AI Search Flow

```text
1. Client calls GET /api/v1/files/search?q=... with a JWT.
2. Security validates the JWT and exposes the authenticated user id.
3. FileAiIndexingService embeds the query.
4. Repository loads only INDEXED rows for that owner id.
5. Service computes similarity scores and sorts results.
6. API returns file id, filename, summary, tags, and score.
```

## Why Not Store Files In PostgreSQL?

PostgreSQL can store binary data, but that is not the right default for a file storage service.

Reasons:

- Large binary data can make backups, replication, and database performance harder.
- Object storage is designed for file bytes and large payloads.
- PostgreSQL is better used for metadata, ownership, indexes, and transactions.
- This mirrors common production architecture.

## Current Limitations

- Upload is single-request multipart only.
- No deduplication yet.
- JWT secret is currently configured for local development and must be replaced before deployment.
- AI extraction currently supports text-like files, not PDF parsing or image OCR.
- Current search stores vectors as text for portability; `pgvector` is a natural production upgrade.
- Integration tests cover JWT-protected upload, list, download, cross-user access control, share links, rate limiting, and owner-scoped AI search with an in-memory object-storage mock.

## Future Architecture Changes

### Chunked Upload

Add upload sessions:

```text
POST /uploads
PUT /uploads/{uploadId}/parts/{partNumber}
POST /uploads/{uploadId}/complete
```

### Deduplication

Move object storage identity into a separate `file_blobs` table keyed by SHA-256. Multiple user-visible files can point to the same blob when content is identical.
