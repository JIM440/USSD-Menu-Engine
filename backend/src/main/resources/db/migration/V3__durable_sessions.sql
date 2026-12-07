-- Durable checkpoints coordinate input ordering and commit outcomes with deductions.
CREATE TABLE ussd_sessions (
    session_id VARCHAR(128) PRIMARY KEY,
    state_data TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    retain_until TIMESTAMPTZ NOT NULL
);
CREATE INDEX ussd_sessions_retention_idx ON ussd_sessions(retain_until);
