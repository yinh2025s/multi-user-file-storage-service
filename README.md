# Multi-User File Storage Service

Backend service for uploading, listing, and downloading user-owned files.

## Documentation

- [Project context](PROJECT_CONTEXT.md)
- [API reference](docs/api.md)
- [Database schema](docs/schema.md)
- [Architecture](docs/architecture.md)
- [Learning log](docs/learning_log.md)

## MVP Scope

This first version intentionally keeps authentication simple: the client sends an `X-User-Id` header. Later milestones will replace that with real auth while preserving the same ownership model.

Current features:

- Spring Boot REST API
- PostgreSQL metadata storage
- MinIO/S3-compatible object storage
- Flyway database migration
- Docker Compose for local infrastructure
- Basic validation and error responses
- Service/controller tests for beginner-friendly feedback loops

## Run Locally

Start dependencies:

```bash
docker compose up -d postgres redis minio create-bucket
```

PostgreSQL is exposed on host port `5433` to avoid conflicts with local PostgreSQL installs.

Run the app:

```bash
mvn spring-boot:run
```

Health check:

```bash
curl http://localhost:8080/actuator/health
```

Upload a file:

```bash
curl -X POST http://localhost:8080/api/v1/files \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -F "file=@README.md"
```

List files:

```bash
curl http://localhost:8080/api/v1/files \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111"
```

Download a file:

```bash
curl -L http://localhost:8080/api/v1/files/{fileId}/download \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -o downloaded-file
```

Run tests:

```bash
mvn test
```

## Milestones

1. MVP file upload/download with metadata and object storage.
2. Real users and authentication with Spring Security + JWT.
3. Share links with expiring public tokens.
4. Chunked upload for large files.
5. File deduplication using SHA-256.
6. Redis rate limiting and abuse controls.
7. Integration tests with Testcontainers.
8. Deployment-ready Docker image and production README.

## Interview Story

Core design idea: PostgreSQL owns searchable metadata and authorization state, while MinIO/S3 owns large file bytes. The API never stores file bytes in the database. This matches how production systems split transactional data from blob storage.
