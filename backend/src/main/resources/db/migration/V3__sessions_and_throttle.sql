-- Server-side sessions and database-backed login throttling.

CREATE TABLE user_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    token_hash CHAR(64) NOT NULL,
    state VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL,
    idle_expires_at TIMESTAMPTZ NOT NULL,
    absolute_expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    revoke_reason VARCHAR(64),
    created_ip INET,
    user_agent VARCHAR(512),
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT user_sessions_token_hash_unique UNIQUE (token_hash),
    CONSTRAINT user_sessions_state_check CHECK (state IN ('PASSWORD_CHANGE_REQUIRED', 'MFA_ENROLLMENT_REQUIRED', 'MFA_CHALLENGE_REQUIRED', 'ACTIVE')),
    CONSTRAINT user_sessions_revoke_reason_check CHECK (revoke_reason IS NULL OR revoke_reason IN ('LOGOUT', 'PASSWORD_CHANGED', 'PASSWORD_RESET', 'DEACTIVATED', 'MFA_RESET', 'ADMIN_REVOKED', 'SECURITY')),
    CONSTRAINT user_sessions_revocation_shape CHECK (revoked_at IS NULL OR revoke_reason IS NOT NULL),
    CONSTRAINT user_sessions_expiry_order CHECK (idle_expires_at <= absolute_expires_at)
);

CREATE INDEX user_sessions_user_idx ON user_sessions (user_id, revoked_at);
CREATE INDEX user_sessions_idle_expiry_idx ON user_sessions (idle_expires_at);
CREATE INDEX user_sessions_absolute_expiry_idx ON user_sessions (absolute_expires_at);

CREATE TABLE login_attempts (
    id UUID PRIMARY KEY,
    subject_hash CHAR(64) NOT NULL,
    source_hash CHAR(64) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    successful BOOLEAN NOT NULL
);

CREATE INDEX login_attempts_subject_idx ON login_attempts (subject_hash, occurred_at);
CREATE INDEX login_attempts_source_idx ON login_attempts (source_hash, occurred_at);
CREATE INDEX login_attempts_occurred_at_idx ON login_attempts (occurred_at);
