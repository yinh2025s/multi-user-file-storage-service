# Multi-User File Storage Service

Backend service for uploading, listing, and downloading user-owned files.

## Documentation

- [Project context](PROJECT_CONTEXT.md)
- [API reference](docs/api.md)
- [Database schema](docs/schema.md)
- [Architecture](docs/architecture.md)
- [Deployment](docs/deployment.md)
- [Learning log](docs/learning_log.md)
- [Resume notes](docs/resume_notes.md)

## MVP Scope

The service now uses real users and stateless JWT authentication. File APIs use the authenticated user identity from Spring Security instead of trusting a client-provided user id.

Current features:

- Spring Boot REST API
- User registration and login with Spring Security + JWT
- PostgreSQL metadata storage
- Redis rate limiting for upload and download abuse control
- Expiring share links for public file downloads
- Asynchronous AI indexing for text-like files with summaries, tags, and owner-scoped search
- Pluggable object storage with MinIO for local/demo runs and AWS S3 for production deployment
- Flyway database migration
- Docker Compose for local infrastructure
- Basic validation and error responses
- Unit and integration tests for auth, ownership, and file workflows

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

Register a user:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"student@example.com","password":"password123"}'
```

Login:

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"student@example.com","password":"password123"}'
```

Upload a file:

```bash
curl -X POST http://localhost:8080/api/v1/files \
  -H "Authorization: Bearer <access-token>" \
  -F "file=@README.md"
```

List files:

```bash
curl http://localhost:8080/api/v1/files \
  -H "Authorization: Bearer <access-token>"
```

Download a file:

```bash
curl -L http://localhost:8080/api/v1/files/{fileId}/download \
  -H "Authorization: Bearer <access-token>" \
  -o downloaded-file
```

Read AI-generated file insights:

```bash
curl http://localhost:8080/api/v1/files/{fileId}/insights \
  -H "Authorization: Bearer <access-token>"
```

Search your indexed files:

```bash
curl "http://localhost:8080/api/v1/files/search?q=postgres%20redis%20storage" \
  -H "Authorization: Bearer <access-token>"
```

Run tests:

```bash
mvn test
```

## Run As A Deployment Stack With MinIO

Create a private environment file and replace the placeholder secrets:

```bash
cp .env.example .env
```

Start the production-like Docker Compose stack:

```bash
docker compose --env-file .env -f docker-compose.prod.yml up -d --build
```

The deployed stack runs the API, PostgreSQL, Redis, and MinIO in containers. Only the API is exposed on host port `8080`; database, cache, and object storage traffic stays inside the Docker network.

## Run As A Deployment Stack With AWS S3

Create an S3 bucket first, then create a private environment file:

```bash
cp .env.aws-s3.example .env
```

Set `APP_STORAGE_BUCKET`, `APP_STORAGE_REGION`, and a strong `APP_SECURITY_JWT_SECRET`. If the server has an IAM role, leave `APP_STORAGE_ACCESS_KEY` and `APP_STORAGE_SECRET_KEY` blank.

Start the AWS S3 deployment stack:

```bash
docker compose --env-file .env -f docker-compose.aws-s3.yml up -d --build
```

For a reverse-proxy deployment, use:

```bash
docker compose --env-file .env -f docker-compose.aws-s3.caddy.yml up -d --build
```

The Caddy stack exposes ports `80` and `443` and keeps the Spring Boot app on the internal Docker network.

Current verified HTTPS demo endpoint:

```bash
curl https://54-147-47-171.sslip.io/actuator/health
```

## Milestones

1. MVP file upload/download with metadata and object storage.
2. Real users and authentication with Spring Security + JWT.
3. Integration tests for authenticated upload/list/download workflows.
4. Redis rate limiting and abuse controls.
5. Share links with expiring public tokens.
6. Pluggable object storage with MinIO and AWS S3 implementations.
7. Deployment-ready Docker image and production Compose stack.
8. HTTPS reverse-proxy deployment with Caddy.
9. Asynchronous AI indexing with summaries, tags, and owner-scoped file search.
10. Chunked upload for large files.
11. File deduplication using SHA-256.

## Interview Story

Core design idea: PostgreSQL owns searchable metadata, users, authorization state, share-link records, and lightweight AI indexes, while object storage owns large file bytes. The API never stores file bytes in the database. Local and demo deployments use MinIO, while production can switch to AWS S3 through a storage-provider configuration flag. Spring Security validates JWTs before protected file endpoints run, then the service layer uses the authenticated user id for ownership checks. Redis protects upload and download endpoints with fixed-window rate limits implemented with atomic Lua scripting. Share links store only a SHA-256 token hash and expire automatically. After upload commits, an async indexing worker extracts text-like content, generates a summary, tags, and an embedding-style vector, then search only scans files owned by the authenticated user. Integration tests cover authenticated upload, list, download, cross-user access control, public share downloads, and owner-scoped AI search.
