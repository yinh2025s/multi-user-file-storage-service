CREATE TABLE share_links (
    id UUID PRIMARY KEY,
    file_id UUID NOT NULL REFERENCES files(id),
    owner_id UUID NOT NULL REFERENCES users(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_share_links_file_id ON share_links (file_id);
CREATE INDEX idx_share_links_owner_created_at ON share_links (owner_id, created_at DESC);
CREATE INDEX idx_share_links_expires_at ON share_links (expires_at);
