CREATE TABLE file_ai_indexes (
    file_id UUID PRIMARY KEY REFERENCES files(id) ON DELETE CASCADE,
    owner_id UUID NOT NULL REFERENCES users(id),
    status VARCHAR(32) NOT NULL,
    summary VARCHAR(1000),
    tags VARCHAR(1000),
    extracted_text TEXT,
    embedding TEXT,
    error_message VARCHAR(1000),
    indexed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_file_ai_indexes_owner_status ON file_ai_indexes (owner_id, status);
