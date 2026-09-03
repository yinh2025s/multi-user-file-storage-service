# Database Schema

The database stores file metadata, ownership, and lookup fields. File bytes are stored in MinIO, not PostgreSQL.

## Migration Files

| Version | File | Purpose |
| --- | --- | --- |
| `V1` | `V1__create_files_table.sql` | Create the initial `files` table |
| `V2` | `V2__change_sha256_to_varchar.sql` | Align `sha256` column type with the JPA entity |
| `V3` | `V3__create_users_table.sql` | Create users for registration and login |
| `V4` | `V4__create_share_links_table.sql` | Create expiring share links |
| `V5` | `V5__create_file_ai_indexes_table.sql` | Create async AI index records for summaries, tags, and search |

## `users`

Stores real account identity. Passwords are stored as BCrypt hashes, never as plaintext.

| Column | Type | Nullable | Description |
| --- | --- | --- | --- |
| `id` | `UUID` | no | User id used as the authenticated owner id |
| `email` | `VARCHAR(320)` | no | Normalized unique email address |
| `password_hash` | `VARCHAR(255)` | no | BCrypt password hash |
| `created_at` | `TIMESTAMPTZ` | no | Registration timestamp |

Indexes:

| Index | Columns | Why it exists |
| --- | --- | --- |
| `users_pkey` | `id` | Fast lookup by user id |
| `users_email_key` | `email` | Enforces one account per email |
| `idx_users_email` | `email` | Fast login lookup by email |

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

## `share_links`

Stores expiring public download links. Raw share tokens are returned once at creation time and are not stored in the database.

| Column | Type | Nullable | Description |
| --- | --- | --- | --- |
| `id` | `UUID` | no | Public share link id |
| `file_id` | `UUID` | no | Shared file id |
| `owner_id` | `UUID` | no | User who created the share link |
| `token_hash` | `VARCHAR(64)` | no | SHA-256 hash of the raw share token |
| `expires_at` | `TIMESTAMPTZ` | no | Time after which the link is invalid |
| `revoked_at` | `TIMESTAMPTZ` | yes | Future support for manual revocation |
| `created_at` | `TIMESTAMPTZ` | no | Share creation timestamp |

Indexes:

| Index | Columns | Why it exists |
| --- | --- | --- |
| `share_links_pkey` | `id` | Fast lookup by share id |
| `share_links_token_hash_key` | `token_hash` | Fast token validation and uniqueness |
| `idx_share_links_file_id` | `file_id` | Find links for a file |
| `idx_share_links_owner_created_at` | `owner_id`, `created_at DESC` | Future "my share links" listing |
| `idx_share_links_expires_at` | `expires_at` | Future cleanup of expired links |

## `file_ai_indexes`

Stores derived AI/search data for uploaded files. File bytes remain in object storage; this table only stores extracted text and compact derived metadata.

| Column | Type | Nullable | Description |
| --- | --- | --- | --- |
| `file_id` | `UUID` | no | Primary key and foreign key to `files.id` |
| `owner_id` | `UUID` | no | User who owns the indexed file |
| `status` | `VARCHAR(32)` | no | `PENDING`, `INDEXED`, `SKIPPED`, or `FAILED` |
| `summary` | `VARCHAR(1000)` | yes | Generated short summary |
| `tags` | `VARCHAR(1000)` | yes | Comma-separated generated tags |
| `extracted_text` | `TEXT` | yes | Text extracted from supported text-like files |
| `embedding` | `TEXT` | yes | Serialized vector used by the local search implementation |
| `error_message` | `VARCHAR(1000)` | yes | Reason for skipped or failed indexing |
| `indexed_at` | `TIMESTAMPTZ` | yes | Time indexing completed, skipped, or failed |
| `created_at` | `TIMESTAMPTZ` | no | Index row creation timestamp |
| `updated_at` | `TIMESTAMPTZ` | no | Last index row update timestamp |

Indexes:

| Index | Columns | Why it exists |
| --- | --- | --- |
| `file_ai_indexes_pkey` | `file_id` | One AI index per uploaded file |
| `idx_file_ai_indexes_owner_status` | `owner_id`, `status` | Fast owner-scoped search over successfully indexed files |

Design notes:

- `file_id` uses `ON DELETE CASCADE`, so deleting a file can remove its derived AI index automatically.
- Search still uses `owner_id` from the JWT-authenticated user. AI indexes do not weaken the original file ownership model.
- The current vector is stored as text for portability across PostgreSQL and H2 tests. A production semantic-search upgrade can replace this with `pgvector` while keeping the API shape.

## Future Tables

Likely next tables:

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
