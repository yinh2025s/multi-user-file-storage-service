# Learning Log

This file tracks engineering decisions, debugging notes, and concepts to review. It is meant to help explain the project in interviews and keep future work grounded.

## 2026-06-07 - MVP 1

Built the first runnable version of the service.

Implemented:

- Spring Boot Maven project
- Docker Compose for PostgreSQL, Redis, and MinIO
- Flyway migrations
- `files` metadata table
- JPA entity and repository
- Upload endpoint
- List endpoint
- Download endpoint
- Error response handler
- Basic tests

Verified manually:

- Health endpoint returned `UP`.
- Uploading `README.md` created metadata and stored bytes in MinIO.
- Listing returned the uploaded file.
- Download returned the same content.
- SHA-256 of original and downloaded file matched.

## Important Concepts Learned

### Metadata vs file bytes

PostgreSQL stores structured metadata:

- file id
- owner id
- filename
- size
- content type
- SHA-256
- object storage location

MinIO stores the actual file bytes.

This split is important because object storage scales better for binary data, while the database is better for queries and ownership checks.

### Ownership checks

Download uses both:

```text
file id
owner id
```

This means a user cannot download another user's file just by knowing the file id.

### Flyway migrations

Flyway records which database migrations have run. This lets the schema evolve over time instead of relying on Hibernate to create tables automatically.

Important setting:

```yaml
spring.jpa.hibernate.ddl-auto: validate
```

This makes Hibernate check that the Java entity matches the database schema on startup.

### A real bug caught by schema validation

The first migration used:

```sql
sha256 CHAR(64)
```

The JPA entity expected:

```java
@Column(length = 64)
private String sha256;
```

Hibernate treated that as `VARCHAR(64)`, so startup failed. The fix was a second migration:

```sql
ALTER TABLE files
    ALTER COLUMN sha256 TYPE VARCHAR(64);
```

This is a good interview detail because it shows why schema validation is useful.

### Port conflict

Local port `5432` was already in use, so Docker Compose maps PostgreSQL to host port `5433`:

```yaml
ports:
  - "5433:5432"
```

The container still uses normal PostgreSQL port `5432` internally.

## Things I Should Be Able To Explain

- Why file bytes should not be stored directly in PostgreSQL.
- Why `object_key` is unique.
- Why `idx_files_owner_created_at` helps list files.
- Why `sha256` is useful for future deduplication.
- Why `X-User-Id` is only a temporary shortcut.
- How Flyway differs from `ddl-auto: create`.
- What happens during upload from HTTP request to MinIO and PostgreSQL.
- What happens during download from API request to ownership check to object storage stream.

## 2026-08-29 - Auth integration tests

Added an integration test that exercises the authenticated file workflow through MockMvc.

Verified:

- File APIs reject missing JWTs with `401`.
- A registered user can log in, upload a file, list it, and download the same bytes.
- A different authenticated user receives `404` when trying to download someone else's file.

Testing design:

- The test starts the Spring Boot application context.
- H2 is used for the test database.
- MinIO is mocked with an in-memory map so the test does not require Docker.
- The MinIO mock consumes the upload stream, which is important because SHA-256 is computed while the stream is read.

Interview point:

Integration tests are different from isolated unit tests because they verify that HTTP routing, validation, Spring Security, service logic, and persistence work together.

## 2026-08-29 - Redis rate limiting

Added per-user rate limiting for authenticated upload and download endpoints.

Default limits:

- Upload: 10 requests per user per minute.
- Download: 60 requests per user per minute.

Implementation:

- `RateLimitFilter` runs after JWT authentication.
- The filter only limits expensive file-byte paths: upload and download.
- `RateLimitService` stores counters in Redis with keys like `rate-limit:upload:{userId}`.
- A Redis Lua script runs `INCR` and `PEXPIRE` together so a counter is not left without a TTL.

Interview point:

Redis protects the application from abuse before expensive MinIO and database work happens. The Lua script matters because separate `INCR` and `EXPIRE` calls are not atomic.

Smoke test:

- Started PostgreSQL, Redis, and MinIO with Docker Compose.
- Started Spring Boot locally.
- Registered one user and used its JWT.
- Sent 11 upload requests within one minute.
- The first 10 returned `200`; the 11th returned `429`.

## 2026-08-30 - Expiring share links

Added public file sharing through expiring tokens.

Implemented:

- Authenticated owners can create share links for their files.
- Share links use random URL-safe tokens.
- PostgreSQL stores only `token_hash`, not the raw token.
- Public clients can download with `GET /api/v1/shares/{token}/download`.
- Missing, expired, revoked, or invalid links return `404`.

Security decisions:

- Creating a share link first checks `fileId + ownerId`, so users cannot share files they do not own.
- Raw tokens are shown once because storing token hashes limits damage if the database leaks.
- Share download does not require JWT because the unguessable token acts as scoped access.

Interview point:

This is similar to password storage: compare hashes instead of storing secrets directly. The difference is that share tokens are generated by the server and can expire.

Smoke test:

- Started the app with Docker-backed PostgreSQL, Redis, and MinIO.
- Flyway applied `V4__create_share_links_table.sql`.
- Registered a user, uploaded `README.md`, and created a one-hour share link.
- Downloaded the file through the public share URL without JWT.
- SHA-256 matched the original file.

## 2026-08-30 - Deployment packaging

Added a production-style Docker deployment path.

Implemented:

- Multi-stage Dockerfile for building the Spring Boot jar and running it on a smaller JRE image.
- `.env.example` for runtime configuration.
- `docker-compose.prod.yml` for API, PostgreSQL, Redis, MinIO, and bucket creation.
- Deployment documentation explaining local production-like run and cloud VM shape.

Design decision:

Only the API port is exposed to the host. PostgreSQL, Redis, and MinIO communicate with the API over Docker's internal network, which is closer to how a real backend service should be deployed.

Interview point:

The application does not hard-code infrastructure endpoints or secrets. It reads them from environment variables, which makes the same image usable in local Compose, a VM, or a future managed-cloud setup.

## 2026-08-30 - AWS S3 storage provider

Added a pluggable object storage boundary.

Implemented:

- `ObjectStorageService` interface for storing and retrieving file bytes.
- MinIO implementation for local and demo deployments.
- AWS S3 implementation for production object storage.
- Separate Docker Compose file for the AWS S3 deployment shape.

Design decision:

`FileStorageService` no longer depends directly on MinIO or AWS SDK classes. It depends on the object storage interface, which keeps file business logic separate from infrastructure clients.

Interview point:

This is dependency inversion. The core service owns the business workflow, while infrastructure adapters handle MinIO or S3 details. That makes the production deployment more realistic without rewriting upload, download, ownership, or share-link logic.

## 2026-08-30 - EC2 + AWS S3 deployment

Deployed the service to AWS.

Deployment shape:

- EC2 runs the Spring Boot API container.
- EC2 runs PostgreSQL and Redis containers with Docker Compose.
- AWS S3 stores file bytes in a private bucket.
- EC2 uses an IAM role instead of static AWS access keys.

Verified:

- Docker, Docker Compose, and Buildx were installed on Amazon Linux 2023.
- The production image built successfully on EC2.
- Flyway applied all 4 database migrations on the EC2 PostgreSQL container.
- Public health check returned `UP`.
- Public end-to-end smoke test passed: register, authenticate, upload to S3, download through API, and compare bytes.

Interview point:

This is no longer only a local project. The backend has a real public deployment path with private S3 storage, least-privilege IAM access, JWT-protected APIs, PostgreSQL metadata, and Redis rate limiting.

## 2026-08-30 - Reverse proxy path

Added and verified a Caddy-based HTTPS deployment path.

Implemented:

- `deploy/Caddyfile` for routing public HTTPS traffic to the internal Spring Boot app.
- `docker-compose.aws-s3.caddy.yml` where only Caddy publishes public ports.
- A temporary `sslip.io` hostname that resolves to the EC2 public IP.
- Automatic Let's Encrypt certificate management through Caddy.

Design decision:

The Spring Boot container should not be the public edge in a mature deployment. A reverse proxy owns public HTTP/HTTPS traffic and forwards requests to the app over the internal Docker network.

Interview point:

This separates application logic from edge concerns such as TLS termination, certificate renewal, and public port exposure.

Verified:

- HTTPS health check through Caddy returned `HTTP/2 200`.
- Public HTTPS end-to-end smoke test through Caddy passed: registration, JWT authentication, upload to S3, download through the API, and byte comparison.
- Raw public `8080` no longer reaches the Spring Boot container because the app exposes `8080` only inside Docker.

Security note:

Public `80` and `443` must be open for Caddy and Let's Encrypt, but SSH should stay restricted to the developer's IP. Application traffic should use HTTPS, while public `8080` should remain closed.

## 2026-09-01 - Async AI indexing and owner-scoped search

Added an AI-style indexing workflow for uploaded text-like files.

Implemented:

- `file_ai_indexes` table for derived summary, tags, extracted text, vector data, indexing status, and errors.
- File-upload domain event published after metadata is saved.
- `@TransactionalEventListener(phase = AFTER_COMMIT)` so indexing starts only after the upload transaction commits.
- Bounded async executor for background indexing.
- Text extractor for text-like files with a maximum character limit.
- `DocumentAnalyzer` interface as the AI provider boundary.
- Local deterministic analyzer for summary, tags, and embedding-style vectors without requiring an external API key.
- `GET /api/v1/files/{fileId}/insights` for index status and generated insights.
- `GET /api/v1/files/search?q=...` for owner-scoped indexed file search.

Design decision:

AI indexing is a side effect of upload, but it is not part of the synchronous upload response. Upload should return after durable object storage and metadata persistence. Summarization/search indexing can happen later because it is derived data.

Interview point:

This uses an event-driven async pattern inside a Spring Boot monolith. The important boundary is not "microservices"; it is separating the critical write path from slower derived-data work. The authenticated `owner_id` is still applied when reading insights and search results, so the AI feature does not bypass authorization.

Concurrency point:

The indexing worker uses a bounded thread pool. This avoids blocking request threads on file analysis and avoids creating unlimited background threads under bursty upload traffic. Vector serialization avoids shared mutable formatter state because async workers can run concurrently.

Future upgrade:

Replace `LocalDocumentAnalyzer` with an external LLM/embedding adapter and move vector storage from text serialization to PostgreSQL `pgvector`. The controller and service contract can stay mostly the same.

Verified:

- Local Maven test suite passed with 17 tests.
- EC2 deployment was updated with the AI index migration.
- Flyway migrated the remote PostgreSQL schema to version 5.
- Public HTTPS smoke test passed: register, upload a text file to S3, poll insights until `INDEXED`, and search the authenticated user's indexed files.
- Remote Maven image build was too heavy for the small EC2 instance, so deployment switched to a runtime-only Docker image built from a locally packaged Spring Boot jar.

## Next Study Topics

1. Spring Security basics.
2. Password hashing with BCrypt.
3. JWT structure and validation.
4. HTTP multipart upload internals.
5. S3 object keys and bucket design.
6. Database indexes and query plans.
7. Redis counters and TTLs for rate limiting.
8. Public token design and secret hashing.
9. Spring async execution and transaction event listeners.
10. Embeddings, vector similarity, and `pgvector`.

## Next Coding Step

Add SHA-256-based file deduplication or replace the local analyzer with a hosted embedding provider.
