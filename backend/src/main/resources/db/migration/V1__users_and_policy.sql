-- K9Ops identity foundation: users and the singleton system policy.
-- No seed rows: the interactive installer creates the first administrator atomically.

CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL,
    mfa_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    mfa_secret_ref VARCHAR(512),
    mfa_enrolled_at TIMESTAMPTZ,
    mfa_enrollment_started_at TIMESTAMPTZ,
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    password_changed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT users_email_lowercase CHECK (email = lower(email)),
    CONSTRAINT users_role_check CHECK (role IN ('ADMIN', 'OPERATOR', 'VIEWER')),
    CONSTRAINT users_display_name_length CHECK (char_length(display_name) BETWEEN 1 AND 120),
    CONSTRAINT users_password_argon2 CHECK (password_hash LIKE '$argon2id$%'),
    CONSTRAINT users_mfa_secret_required CHECK (mfa_enabled = FALSE OR mfa_secret_ref IS NOT NULL),
    CONSTRAINT users_mfa_enrolled_required CHECK (mfa_enabled = FALSE OR mfa_enrolled_at IS NOT NULL)
);

CREATE UNIQUE INDEX users_email_unique ON users (email);
CREATE INDEX users_role_active_idx ON users (role, active);

CREATE TABLE system_settings (
    id SMALLINT PRIMARY KEY,
    single_operator_mode BOOLEAN NOT NULL DEFAULT FALSE,
    mfa_required_for_privileged_roles BOOLEAN NOT NULL DEFAULT TRUE,
    audit_retention_days INTEGER NOT NULL DEFAULT 365 CHECK (audit_retention_days BETWEEN 1 AND 3650),
    check_retention_days INTEGER NOT NULL DEFAULT 30 CHECK (check_retention_days BETWEEN 1 AND 3650),
    finding_stale_after_seconds INTEGER NOT NULL DEFAULT 86400 CHECK (finding_stale_after_seconds BETWEEN 60 AND 31536000),
    finding_retention_days INTEGER NOT NULL DEFAULT 90 CHECK (finding_retention_days BETWEEN 1 AND 3650),
    sbom_stale_after_seconds INTEGER NOT NULL DEFAULT 604800 CHECK (sbom_stale_after_seconds BETWEEN 60 AND 31536000),
    ephemeral_resource_retention_days INTEGER NOT NULL DEFAULT 7 CHECK (ephemeral_resource_retention_days BETWEEN 1 AND 365),
    push_reporting_interval_seconds INTEGER CHECK (push_reporting_interval_seconds >= 30),
    execution_log_retention_days INTEGER CHECK (execution_log_retention_days >= 1),
    installation_completed_at TIMESTAMPTZ,
    updated_by_user_id UUID REFERENCES users (id),
    updated_at TIMESTAMPTZ NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT system_settings_singleton CHECK (id = 1)
);
