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

## Next Study Topics

1. Spring Security basics.
2. Password hashing with BCrypt.
3. JWT structure and validation.
4. HTTP multipart upload internals.
5. S3 object keys and bucket design.
6. Database indexes and query plans.
7. Integration testing with Testcontainers.
8. Redis counters and TTLs for rate limiting.

## Next Coding Step

Add real users and authentication.

Planned API:

```text
POST /api/v1/auth/register
POST /api/v1/auth/login
```

After that, file APIs should no longer accept `X-User-Id`. They should get the authenticated user id from Spring Security.
