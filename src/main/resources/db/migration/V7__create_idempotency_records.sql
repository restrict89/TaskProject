CREATE TABLE idempotency_records (
    idempotency_key VARCHAR(255) PRIMARY KEY,
    request_hash VARCHAR(64) NOT NULL,
    task_id UUID REFERENCES tasks(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
