# Project Context

## Goal

Build a backend-focused multi-user file storage service that can be run locally, tested, deployed, explained in interviews, and listed as a serious SDE internship resume project.

Target role: 2027 Summer SDE Intern.

Target stack:

- Java 21
- Spring Boot
- PostgreSQL
- Redis
- MinIO / S3-compatible object storage
- Docker Compose
- Maven

## Current Stage

MVP 1 is implemented.

The service currently supports:

- Uploading a file with a temporary `X-User-Id` request header.
- Listing files owned by that user.
- Downloading a file only when the `X-User-Id` matches the file owner.
- Storing file bytes in MinIO.
- Storing file metadata in PostgreSQL.
- Managing schema changes with Flyway.
- Running PostgreSQL, Redis, and MinIO with Docker Compose.
- Running basic repository and mapping tests.

## Key Design Decision

The database stores metadata and ownership. Object storage stores bytes.

This matters because databases are good at structured queries, transactions, indexes, and authorization checks. Object storage is better for large binary files. Production systems commonly split these responsibilities.

## Temporary MVP Shortcut

Authentication is not real yet. The API currently trusts:

```http
X-User-Id: 11111111-1111-1111-1111-111111111111
```

This is acceptable for the first MVP because it lets us build the file ownership model before adding Spring Security and JWT. The next major milestone should replace this with real user registration and login.

## Local Ports

- App: `8080`
- PostgreSQL: `5433` on the host, `5432` inside Docker
- Redis: `6379`
- MinIO API: `9000`
- MinIO console: `9001`

## Verified Smoke Test

The MVP has been manually verified end to end:

1. Start Docker services.
2. Start Spring Boot app.
3. Upload `README.md`.
4. List uploaded files.
5. Download uploaded file.
6. Compare SHA-256 of original and downloaded file.

Result: upload/list/download worked, and the SHA-256 values matched.

## Next Milestones

1. Add real `users` table.
2. Add registration and login endpoints.
3. Add Spring Security and JWT auth.
4. Replace `X-User-Id` with authenticated user identity.
5. Add integration tests for upload/download.
6. Add share links with expiration.
7. Add chunked upload.
8. Add deduplication with SHA-256.
9. Add Redis rate limiting.
10. Add production Docker image and deployment notes.

## Interview Angle

A concise way to explain this project:

> I built a multi-user file storage backend using Spring Boot. PostgreSQL stores file metadata and ownership, while MinIO stores the actual file bytes. The API validates file ownership before downloads, uses Flyway for schema migrations, and runs locally through Docker Compose. I started with an MVP upload/list/download flow, then planned auth, sharing, chunked upload, deduplication, and Redis rate limiting as production-style extensions.
