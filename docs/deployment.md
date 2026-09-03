# Deployment

This project has two deployment shapes:

- Self-contained deployment with MinIO.
- Production-style deployment with AWS S3.

The self-contained stack has four services:

- Spring Boot API
- PostgreSQL for users, file metadata, ownership, and share-link metadata
- Redis for rate-limit counters
- MinIO for file bytes

## Production-Like Local Run

Create a private environment file:

```bash
cp .env.example .env
```

Edit `.env` before running the stack. Replace every `change-me-*` value with a strong secret.

Start the stack:

```bash
docker compose --env-file .env -f docker-compose.prod.yml up -d --build
```

Check service status:

```bash
docker compose --env-file .env -f docker-compose.prod.yml ps
```

Check the API:

```bash
curl http://localhost:8080/actuator/health
```

Stop the stack:

```bash
docker compose --env-file .env -f docker-compose.prod.yml down
```

## Cloud Deployment Shape

The simplest real deployment target is one Linux VM running Docker plus AWS S3:

```text
Internet
  |
  v
Reverse proxy / HTTPS
  |
  v
Spring Boot container :8080
  |
  +--> PostgreSQL container
  +--> Redis container
  +--> AWS S3 bucket
```

For an internship project, this is a reasonable first production shape because the service is small and the architecture is easy to explain. The next step after that is to move PostgreSQL and Redis to managed cloud services too.

## VM Deployment With AWS S3

On a Linux VM with Docker and Docker Compose installed:

```bash
git clone <your-repo-url>
cd Multi-User_file_storage
cp .env.aws-s3.example .env
```

Generate a strong JWT secret:

```bash
openssl rand -base64 48
```

Edit `.env`:

- Replace `POSTGRES_PASSWORD`.
- Replace `APP_SECURITY_JWT_SECRET`.
- Replace `APP_STORAGE_BUCKET`.
- Set `APP_STORAGE_REGION` to the bucket region.
- Leave `APP_STORAGE_ACCESS_KEY` and `APP_STORAGE_SECRET_KEY` blank if the VM has an IAM role.
- Keep `APP_AI_ENABLED=true` to index supported text-like uploads asynchronously.

Start the service:

```bash
docker compose --env-file .env -f docker-compose.aws-s3.yml up -d --build
```

Verify:

```bash
curl http://<server-public-ip>:8080/actuator/health
```

For a short demo, exposing `8080` can prove the backend works. For a real public deployment, put a reverse proxy with HTTPS in front of the app and do not expose internal service ports.

## Reverse Proxy Deployment

The stronger public deployment shape uses Caddy as the public entrypoint:

```text
Internet
  |
  v
Caddy :80/:443
  |
  v
Spring Boot app :8080
```

Start the Caddy-based stack:

```bash
docker compose --env-file .env -f docker-compose.aws-s3.caddy.yml up -d --build
```

On small EC2 instances, building the full Maven image remotely can consume too much CPU and memory. A lighter deployment path is to build the jar locally, upload it as `app.jar`, and use the runtime-only Dockerfile:

```bash
mvn -DskipTests package
cp target/file-storage-service-0.0.1-SNAPSHOT.jar app.jar
docker compose --env-file .env \
  -f docker-compose.aws-s3.caddy.yml \
  -f docker-compose.runtime.yml \
  up -d --build
```

This keeps the EC2 build step small because Docker only copies the already-built Spring Boot jar into a JRE image.

Verify through the reverse proxy:

```bash
curl http://<server-public-ip>/actuator/health
```

To enable HTTPS, use a domain that resolves to the EC2 public IP. For a temporary demo domain, `sslip.io` can map the IP address directly:

```text
54-147-47-171.sslip.io -> 54.147.47.171
```

Then configure `deploy/Caddyfile` with that hostname:

```text
54-147-47-171.sslip.io {
    reverse_proxy app:8080
}
```

Caddy will request and renew HTTPS certificates automatically. The EC2 security group must allow public inbound traffic on `80` and `443` so Let's Encrypt can validate the domain. Keep SSH restricted to your own IP and keep public `8080` closed.

Current verified EC2 HTTPS endpoint:

```text
https://54-147-47-171.sslip.io/actuator/health
```

The HTTPS public path has been smoke-tested with registration, JWT authentication, upload to S3, download through the API, byte comparison, AI insights, and owner-scoped file search.

AI insights and file search are also available through the same HTTPS API:

```bash
curl https://54-147-47-171.sslip.io/api/v1/files/{fileId}/insights \
  -H "Authorization: Bearer <access-token>"
```

```bash
curl "https://54-147-47-171.sslip.io/api/v1/files/search?q=postgres%20redis%20storage" \
  -H "Authorization: Bearer <access-token>"
```

For a permanent deployment, replace the `sslip.io` hostname with a real domain such as `api.your-domain.com` after pointing its DNS `A` record to the EC2 public IP.

## S3 Permission Model

Keep the S3 bucket private. Users should never upload to or download from S3 directly in this version of the project.

The request path stays:

```text
Client -> Spring Boot API -> owner check / share-token check -> AWS S3
```

The application only needs object-level permissions for its bucket:

- `s3:PutObject` for uploads.
- `s3:GetObject` for downloads.

The service does not need to list the S3 bucket for normal file listing because PostgreSQL is the source of truth for file metadata.

## VM Deployment With MinIO

Use this when you want the whole demo to run on one VM without AWS S3:

```bash
cp .env.example .env
docker compose --env-file .env -f docker-compose.prod.yml up -d --build
```

This mode is useful for demos, but AWS S3 is a stronger production story because file bytes are not tied to one VM disk.

## Required Production Changes

- Use a strong JWT secret with at least 32 random bytes.
- Do not commit `.env`.
- Put the API behind HTTPS before sharing it publicly.
- Keep PostgreSQL, Redis, MinIO, and the Spring Boot `8080` port private in the final HTTPS setup.
- Keep the S3 bucket private.
- Back up PostgreSQL and MinIO volumes.
- Use IAM roles instead of static AWS access keys when deploying on AWS.
- Remove public `8080` from the EC2 security group once the reverse proxy path is verified.
- If replacing the local analyzer with an external LLM API, store that API key in `.env` or a managed secret store, never in source control.

## Interview Explanation

The service is packaged as a Docker image and deployed with Docker Compose. Runtime configuration comes from environment variables, so secrets and infrastructure endpoints are not hard-coded. The application container connects to PostgreSQL for metadata and AI indexes, Redis for rate limiting, and either MinIO or AWS S3 for object storage. In the AWS S3 deployment, the bucket stays private and all downloads still pass through the API, where JWT and owner checks are enforced before bytes are returned. AI indexing runs asynchronously after upload commit, so deployment does not add an external queue yet, but the design leaves room to move that work to a message queue later.
