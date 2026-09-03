# API Reference

Base URL:

```text
http://localhost:8080
```

Current auth:

```http
Authorization: Bearer <access-token>
```

Use `/api/v1/auth/register` or `/api/v1/auth/login` to get an access token.

Default rate limits:

| Endpoint | Limit |
| --- | --- |
| `POST /api/v1/files` | 10 uploads per authenticated user per minute |
| `GET /api/v1/files/{fileId}/download` | 60 downloads per authenticated user per minute |

## Health Check

```http
GET /actuator/health
```

Example response:

```json
{
  "status": "UP"
}
```

## Register

```http
POST /api/v1/auth/register
Content-Type: application/json
```

Example:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"student@example.com","password":"password123"}'
```

Example response:

```json
{
  "userId": "11111111-1111-1111-1111-111111111111",
  "email": "student@example.com",
  "tokenType": "Bearer",
  "accessToken": "<jwt>"
}
```

## Login

```http
POST /api/v1/auth/login
Content-Type: application/json
```

Example:

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"student@example.com","password":"password123"}'
```

Example response:

```json
{
  "userId": "11111111-1111-1111-1111-111111111111",
  "email": "student@example.com",
  "tokenType": "Bearer",
  "accessToken": "<jwt>"
}
```

## Upload File

```http
POST /api/v1/files
Content-Type: multipart/form-data
Authorization: Bearer <access-token>
```

Form fields:

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `file` | file | yes | File to upload |

Example:

```bash
curl -X POST http://localhost:8080/api/v1/files \
  -H "Authorization: Bearer <access-token>" \
  -F "file=@README.md"
```

Example response:

```json
{
  "id": "e49d9b20-256e-4ce8-ab4b-67a9cb4050f6",
  "originalFilename": "README.md",
  "contentType": "application/octet-stream",
  "sizeBytes": 1977,
  "sha256": "0d69f84845a737d371634a3e0c63332e45b3f3660d5d651fb948dd61812459d4",
  "createdAt": "2026-06-07T20:03:22.640644Z"
}
```

## List Files

```http
GET /api/v1/files
Authorization: Bearer <access-token>
```

Returns files owned by the requesting user, newest first.

Example:

```bash
curl http://localhost:8080/api/v1/files \
  -H "Authorization: Bearer <access-token>"
```

Example response:

```json
[
  {
    "id": "e49d9b20-256e-4ce8-ab4b-67a9cb4050f6",
    "originalFilename": "README.md",
    "contentType": "application/octet-stream",
    "sizeBytes": 1977,
    "sha256": "0d69f84845a737d371634a3e0c63332e45b3f3660d5d651fb948dd61812459d4",
    "createdAt": "2026-06-07T20:03:22.640644Z"
  }
]
```

## Download File

```http
GET /api/v1/files/{fileId}/download
Authorization: Bearer <access-token>
```

Downloads the file if it belongs to the requesting user.

Example:

```bash
curl -L http://localhost:8080/api/v1/files/e49d9b20-256e-4ce8-ab4b-67a9cb4050f6/download \
  -H "Authorization: Bearer <access-token>" \
  -o downloaded-file
```

Response headers:

| Header | Description |
| --- | --- |
| `Content-Type` | Stored content type |
| `Content-Length` | File size in bytes |
| `Content-Disposition` | Attachment filename |

## Get File AI Insights

```http
GET /api/v1/files/{fileId}/insights
Authorization: Bearer <access-token>
```

Returns the indexing state and generated insights for a file owned by the authenticated user. Text-like uploads are indexed asynchronously after the upload transaction commits.

Possible statuses:

| Status | Meaning |
| --- | --- |
| `PENDING` | Upload succeeded, but the async index row is not available yet |
| `INDEXED` | Text was extracted and indexed successfully |
| `SKIPPED` | File type is not currently supported for text extraction, or AI indexing is disabled |
| `FAILED` | Indexing ran but failed |

Example:

```bash
curl http://localhost:8080/api/v1/files/e49d9b20-256e-4ce8-ab4b-67a9cb4050f6/insights \
  -H "Authorization: Bearer <access-token>"
```

Example response:

```json
{
  "fileId": "e49d9b20-256e-4ce8-ab4b-67a9cb4050f6",
  "originalFilename": "notes.txt",
  "status": "INDEXED",
  "summary": "Spring Boot stores metadata in PostgreSQL and streams private file bytes into AWS S3.",
  "tags": ["postgresql", "redis", "spring", "storage"],
  "errorMessage": null,
  "indexedAt": "2026-09-01T19:00:00Z"
}
```

## Search Indexed Files

```http
GET /api/v1/files/search?q={query}&limit={limit}
Authorization: Bearer <access-token>
```

Searches indexed files owned by the authenticated user. The initial implementation uses a local deterministic analyzer so the feature works without external AI API keys. The service boundary is designed so a future hosted embedding provider can replace the local analyzer without changing the controller contract.

Query parameters:

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `q` | string | yes | Search query |
| `limit` | integer | no | Maximum results, clamped between 1 and 25 |

Example:

```bash
curl "http://localhost:8080/api/v1/files/search?q=postgres%20redis%20storage&limit=5" \
  -H "Authorization: Bearer <access-token>"
```

Example response:

```json
[
  {
    "fileId": "e49d9b20-256e-4ce8-ab4b-67a9cb4050f6",
    "originalFilename": "notes.txt",
    "summary": "Spring Boot stores metadata in PostgreSQL and streams private file bytes into AWS S3.",
    "tags": ["postgresql", "redis", "spring", "storage"],
    "score": 0.6123
  }
]
```

## Create Share Link

```http
POST /api/v1/files/{fileId}/shares
Authorization: Bearer <access-token>
Content-Type: application/json
```

Request body:

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `expiresInHours` | integer | no | Expiration window from 1 to 168 hours. Defaults to 24 hours when omitted. |

Example:

```bash
curl -X POST http://localhost:8080/api/v1/files/e49d9b20-256e-4ce8-ab4b-67a9cb4050f6/shares \
  -H "Authorization: Bearer <access-token>" \
  -H "Content-Type: application/json" \
  -d '{"expiresInHours":24}'
```

Example response:

```json
{
  "id": "3a0a39a7-cd3a-4ba7-9674-7b5ab5f1241b",
  "fileId": "e49d9b20-256e-4ce8-ab4b-67a9cb4050f6",
  "token": "<share-token>",
  "expiresAt": "2026-08-31T04:00:00Z",
  "createdAt": "2026-08-30T04:00:00Z"
}
```

The raw token is returned only when the share link is created. The database stores a SHA-256 hash of the token.

## Download Shared File

```http
GET /api/v1/shares/{token}/download
```

This endpoint does not require JWT authentication. Access is controlled by the unguessable share token and expiration time.

Example:

```bash
curl -L http://localhost:8080/api/v1/shares/<share-token>/download \
  -o shared-file
```

## Error Response Shape

Example:

```json
{
  "timestamp": "2026-06-07T20:00:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "File not found.",
  "path": "/api/v1/files/e49d9b20-256e-4ce8-ab4b-67a9cb4050f6/download"
}
```

Common status codes:

| Status | Meaning |
| --- | --- |
| `400` | Bad request, invalid filename, validation failure, empty file |
| `401` | Missing, invalid, or expired access token; invalid login credentials |
| `404` | File/share link does not exist, does not belong to the user, or is expired |
| `409` | Email is already registered |
| `413` | File exceeds upload limit |
| `429` | Upload or download rate limit exceeded |
