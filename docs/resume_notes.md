# Resume Notes

Use this file to turn the project into resume bullets and interview talking points.

## Strong Resume Bullets

- Built a multi-user file storage backend using Java 21, Spring Boot, PostgreSQL, Redis, MinIO/S3-compatible object storage, Docker Compose, and Maven.
- Implemented JWT authentication with BCrypt password hashing and owner-based access control so users can only upload, list, and download their own files.
- Separated searchable file metadata in PostgreSQL from binary file bytes in MinIO, following production-style object storage architecture.
- Designed a pluggable object storage layer supporting MinIO for local/demo deployments and AWS S3 for production.
- Added Redis-backed per-user upload/download rate limiting with atomic Lua scripting to protect storage APIs from abuse.
- Implemented expiring public share links using server-generated URL-safe tokens and SHA-256 token hashes stored in PostgreSQL.
- Added asynchronous AI indexing for uploaded text-like files, generating summaries, tags, and embedding-style vectors for owner-scoped file search.
- Containerized the service with a multi-stage Docker build and production-style Docker Compose stack for API, PostgreSQL, Redis, and MinIO.
- Added a Caddy reverse-proxy deployment path so the public edge can move from raw `8080` HTTP to domain-based HTTPS.
- Added Flyway migrations and integration tests covering authentication, upload/list/download, cross-user authorization, rate limiting, public share downloads, and AI search.

## 60-Second Project Pitch

I built a backend-focused multi-user file storage service with Spring Boot. Users can register, log in with JWT, upload files, list their files, download only files they own, and create expiring public share links. PostgreSQL stores users, file metadata, ownership, share-link records, and derived AI indexes, while object storage stores the actual file bytes. I designed the object storage layer so local and demo deployments can use MinIO, while production can switch to AWS S3 through configuration. Redis is used for per-user upload and download rate limiting, implemented with Lua scripting so counter increment and TTL assignment are atomic. I also added async AI indexing after upload: supported text files are summarized, tagged, embedded, and searched only within the authenticated user's files. The service is containerized with Docker, deployed on AWS EC2, and has a Caddy reverse-proxy path for HTTPS. I used Flyway for schema migration and wrote integration tests for the main authenticated, public-sharing, and AI-search workflows.

## Interview Questions To Prepare

- Why not store file bytes directly in PostgreSQL?
- Why use an object storage interface instead of calling the MinIO or S3 SDK directly from the file service?
- How does `owner_id` prevent cross-user file access?
- What happens during upload from HTTP request to MinIO and PostgreSQL?
- How does JWT verification differ from simply decoding the token?
- Why store only a share token hash instead of the raw token?
- Why use Redis for rate limiting, and why use Lua instead of separate `INCR` and `EXPIRE` calls?
- Why should AI indexing run asynchronously instead of inside the upload request?
- How do insights and AI search preserve owner-based access control?
- How would you replace the local analyzer with a real LLM or embedding API?
- What changes between local development and the Docker Compose deployment stack?
- What is the difference between unit tests and integration tests in this project?

## AI Feature Upgrade Path

The project now has an AI indexing boundary, but the current analyzer is local and deterministic so the demo does not require an external API key.

Potential stronger future bullet after adding hosted embeddings and `pgvector`:

- Built an asynchronous AI indexing workflow for uploaded files, combining text extraction, LLM-generated summaries, and pgvector-based semantic search while preserving user-level access control.
