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
- AWS EC2 + S3 deployment
- Caddy HTTPS reverse proxy

## Current Stage

Deployment-ready MVP is implemented with an AI indexing extension.

The service currently supports:

- Registering a user with email and password.
- Logging in and receiving a signed JWT access token.
- Authenticating protected file APIs with `Authorization: Bearer <access-token>`.
- Hashing passwords with BCrypt before storing them.
- Rate limiting upload and download requests with Redis.
- Creating expiring share links for files.
- Downloading shared files through public share tokens.
- Listing files owned by that user.
- Downloading a file only when the authenticated user matches the file owner.
- Storing file bytes in MinIO locally or AWS S3 in production.
- Storing users, file metadata, share-link records, and AI index metadata in PostgreSQL.
- Asynchronously indexing text-like uploads for summaries, tags, and owner-scoped search.
- Managing schema changes with Flyway.
- Running PostgreSQL, Redis, and MinIO with Docker Compose.
- Running unit and integration tests for auth, ownership, sharing, rate limiting, and AI search workflows.

## Key Design Decision

The database stores metadata and ownership. Object storage stores bytes.

This matters because databases are good at structured queries, transactions, indexes, and authorization checks. Object storage is better for large binary files. Production systems commonly split these responsibilities.

AI summaries and search vectors are derived data, so they live in a separate `file_ai_indexes` table instead of being mixed into the core `files` metadata table. Indexing runs asynchronously after upload commit, which keeps upload latency low and prevents failed indexing from breaking the critical file-write path.

## Authentication Model

The API no longer trusts a caller-provided user id. Clients register or log in to receive a JWT:

```http
Authorization: Bearer <access-token>
```

Spring Security validates the token before protected file controllers run. File services still receive an owner id, but that id now comes from the security context.

## Local Ports

- App: `8080`
- PostgreSQL: `5433` on the host, `5432` inside Docker
- Redis: `6379`
- MinIO API: `9000`
- MinIO console: `9001`
- HTTPS demo endpoint: `https://54-147-47-171.sslip.io`

## Verified Smoke Test

The first MVP was manually verified end to end:

1. Start Docker services.
2. Start Spring Boot app.
3. Upload `README.md`.
4. List uploaded files.
5. Download uploaded file.
6. Compare SHA-256 of original and downloaded file.

Result: upload/list/download worked, and the SHA-256 values matched.

The authentication milestone has been verified with automated tests:

- `AuthServiceTest`
- `JwtServiceTest`
- existing repository and response mapping tests

The authenticated file workflow has been verified with `FileStorageIntegrationTest`:

- Missing JWT returns `401 Unauthorized`.
- A registered user can log in, upload, list, and download a file.
- A second user cannot download the first user's file.

Redis rate limiting has been verified with automated tests:

- `RateLimitServiceTest`
- `RateLimitFilterTest`

It was also smoke tested against local Docker infrastructure:

- Register and authenticate a user.
- Upload `README.md` 11 times in one minute.
- First 10 uploads returned `200`.
- The 11th upload returned `429 Too Many Requests`.

Share links have been verified with integration tests:

- A file owner can create an expiring share link.
- A public client can download through the share token without JWT.
- Another authenticated user cannot create a share link for a file they do not own.

They were also smoke tested against local Docker infrastructure:

- Register and authenticate a user.
- Upload `README.md`.
- Create a one-hour share link.
- Download through the public share token without JWT.
- SHA-256 matched the original file.

AI indexing has been verified with integration tests:

- A text-like uploaded file is indexed asynchronously after upload.
- The owner can read generated insights.
- Search returns indexed files scoped to the authenticated owner.
- Another user cannot read the first user's file insights.

AWS deployment has been verified:

- EC2 runs the app, PostgreSQL, Redis, and Caddy with Docker Compose.
- AWS S3 stores file bytes in a private bucket.
- EC2 uses an IAM role rather than static AWS access keys.
- HTTPS health and end-to-end upload/download smoke tests passed.

## Next Milestones

1. Replace local AI analyzer with a hosted embedding/LLM provider.
2. Move vector storage/search to PostgreSQL `pgvector`.
3. Add chunked upload.
4. Add deduplication with SHA-256.

## Interview Angle

A concise way to explain this project:

> I built a multi-user file storage backend using Spring Boot. PostgreSQL stores users, file metadata, ownership, expiring share links, and derived AI indexes, while MinIO locally or AWS S3 in production stores the actual file bytes. The API uses Spring Security and JWT for authentication, hashes passwords with BCrypt, validates ownership before downloads, and uses Redis Lua scripting for atomic per-user upload/download rate limiting. I added token-hashed public share links, async AI indexing for summaries/tags/search, Flyway migrations, Docker Compose infrastructure, EC2/S3 deployment with HTTPS, and integration tests for authenticated upload, list, download, public sharing, AI search, and cross-user access control.
