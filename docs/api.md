# API Reference

Base URL:

```text
http://localhost:8080
```

Current MVP auth:

```http
X-User-Id: 11111111-1111-1111-1111-111111111111
```

This is a temporary development shortcut. It will be replaced by JWT auth in a later milestone.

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

## Upload File

```http
POST /api/v1/files
Content-Type: multipart/form-data
X-User-Id: <uuid>
```

Form fields:

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `file` | file | yes | File to upload |

Example:

```bash
curl -X POST http://localhost:8080/api/v1/files \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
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
X-User-Id: <uuid>
```

Returns files owned by the requesting user, newest first.

Example:

```bash
curl http://localhost:8080/api/v1/files \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111"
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
X-User-Id: <uuid>
```

Downloads the file if it belongs to the requesting user.

Example:

```bash
curl -L http://localhost:8080/api/v1/files/e49d9b20-256e-4ce8-ab4b-67a9cb4050f6/download \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -o downloaded-file
```

Response headers:

| Header | Description |
| --- | --- |
| `Content-Type` | Stored content type |
| `Content-Length` | File size in bytes |
| `Content-Disposition` | Attachment filename |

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
| `400` | Bad request, invalid filename, missing header, empty file |
| `404` | File does not exist or does not belong to the user |
| `413` | File exceeds upload limit |
