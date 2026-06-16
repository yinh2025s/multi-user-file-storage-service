# Database Schema

The database stores file metadata, ownership, and lookup fields. File bytes are stored in MinIO, not PostgreSQL.

## Migration Files

| Version | File | Purpose |
| --- | --- | --- |
| `V1` | `V1__create_files_table.sql` | Create the initial `files` table |
| `V2` | `V2__change_sha256_to_varchar.sql` | Align `sha256` column type with the JPA entity |

## `files`

Final schema after all migrations:

| Column | Type | Nullable | Description |
| --- | --- | --- | --- |
| `id` | `UUID` | no | Public file id used in API routes |
| `owner_id` | `UUID` | no | User id that owns the file |
| `original_filename` | `VARCHAR(512)` | no | Original client-provided filename after path cleaning |
| `content_type` | `VARCHAR(255)` | no | File MIME type or `application/octet-stream` fallback |
| `size_bytes` | `BIGINT` | no | Size of uploaded file |
| `bucket_name` | `VARCHAR(255)` | no | Object storage bucket |
| `object_key` | `VARCHAR(1024)` | no | Object storage key, unique per stored object |
| `sha256` | `VARCHAR(64)` | no | SHA-256 digest of file content |
| `created_at` | `TIMESTAMPTZ` | no | Upload timestamp |

Indexes:

| Index | Columns | Why it exists |
| --- | --- | --- |
| `files_pkey` | `id` | Fast lookup by file id |
| `files_object_key_key` | `object_key` | Prevent two rows from pointing at the same object key |
| `idx_files_owner_created_at` | `owner_id`, `created_at DESC` | Fast "list my files newest first" query |
| `idx_files_sha256` | `sha256` | Prepares for future deduplication |

## Ownership Model

Every file row has an `owner_id`. Downloads use:

```text
file id + owner id
```

instead of only:

```text
file id
```

This prevents one user from downloading another user's file by guessing or discovering a file id.

## Future Tables

Likely next tables:

### `users`

Stores real account identity.

Expected columns:

- `id`
- `email`
- `password_hash`
- `created_at`

### `share_links`

Stores public or private share tokens.

Expected columns:

- `id`
- `file_id`
- `token_hash`
- `expires_at`
- `created_at`
- `revoked_at`

### `file_blobs`

Optional table for deduplication.

Expected columns:

- `id`
- `sha256`
- `size_bytes`
- `bucket_name`
- `object_key`
- `reference_count`
- `created_at`
