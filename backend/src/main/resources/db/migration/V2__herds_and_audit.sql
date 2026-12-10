-- Herds, environments, service principals and the append-only audit trail.

CREATE TABLE service_principals (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    kind VARCHAR(24) NOT NULL,
    scopes_json JSONB NOT NULL DEFAULT '[]',
    secret_ref VARCHAR(512),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT service_principals_name_unique UNIQUE (name),
    CONSTRAINT service_principals_kind_check CHECK (kind IN ('WORKER', 'SCHEDULER', 'INTEGRATION'))
);

CREATE TABLE herds (
    id UUID PRIMARY KEY,
    slug VARCHAR(100) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    is_system_managed BOOLEAN NOT NULL DEFAULT FALSE,
    push_reporting_interval_seconds INTEGER CHECK (push_reporting_interval_seconds >= 30),
    health_status VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN',
    health_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT herds_slug_unique UNIQUE (slug),
    CONSTRAINT herds_health_status_check CHECK (health_status IN ('UNKNOWN', 'HEALTHY', 'DEGRADED', 'UNHEALTHY')),
    CONSTRAINT herds_slug_format CHECK (slug ~ '^[a-z0-9][a-z0-9-]{0,99}$')
);

CREATE TABLE herd_environments (
    id UUID PRIMARY KEY,
    herd_id UUID NOT NULL REFERENCES herds (id) ON DELETE CASCADE,
    slug VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    kind VARCHAR(24) NOT NULL,
    ephemeral BOOLEAN NOT NULL DEFAULT FALSE,
    reachability_mode VARCHAR(24) NOT NULL DEFAULT 'DIRECT_REACHABLE',
    lifecycle_state VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    require_staging_validation BOOLEAN NOT NULL DEFAULT FALSE,
    push_reporting_interval_seconds INTEGER CHECK (push_reporting_interval_seconds >= 30),
    health_status VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN',
    health_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT herd_environments_herd_slug_unique UNIQUE (herd_id, slug),
    CONSTRAINT herd_environments_id_herd_unique UNIQUE (id, herd_id),
    CONSTRAINT herd_environments_kind_check CHECK (kind IN ('TESTING', 'STAGING', 'PRODUCTION', 'CUSTOM')),
    CONSTRAINT herd_environments_reachability_check CHECK (reachability_mode IN ('DIRECT_REACHABLE', 'UNREACHABLE_LOCAL', 'PUSH_REPORTED')),
    CONSTRAINT herd_environments_lifecycle_check CHECK (lifecycle_state IN ('ACTIVE', 'ARCHIVED')),
    CONSTRAINT herd_environments_health_status_check CHECK (health_status IN ('UNKNOWN', 'HEALTHY', 'DEGRADED', 'UNHEALTHY'))
);

CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    occurred_at TIMESTAMPTZ NOT NULL,
    correlation_id VARCHAR(64) NOT NULL,
    actor_type VARCHAR(16) NOT NULL,
    actor_user_id UUID REFERENCES users (id),
    actor_service_id UUID REFERENCES service_principals (id),
    action VARCHAR(64) NOT NULL,
    severity VARCHAR(16) NOT NULL DEFAULT 'INFO',
    target_type VARCHAR(64),
    target_id VARCHAR(128),
    herd_id UUID REFERENCES herds (id) ON DELETE SET NULL,
    herd_environment_id UUID REFERENCES herd_environments (id) ON DELETE SET NULL,
    maintenance_operation_id UUID,
    outcome VARCHAR(16) NOT NULL,
    single_operator_override BOOLEAN NOT NULL DEFAULT FALSE,
    details_json JSONB NOT NULL DEFAULT '{}',
    CONSTRAINT audit_events_actor_type_check CHECK (actor_type IN ('USER', 'SERVICE', 'SYSTEM', 'UNAUTHENTICATED')),
    CONSTRAINT audit_events_severity_check CHECK (severity IN ('INFO', 'WARNING', 'HIGH', 'CRITICAL')),
    CONSTRAINT audit_events_outcome_check CHECK (outcome IN ('SUCCESS', 'DENIED', 'FAILURE')),
    CONSTRAINT audit_events_actor_shape CHECK (
        (actor_type = 'USER' AND actor_user_id IS NOT NULL AND actor_service_id IS NULL)
        OR (actor_type = 'SERVICE' AND actor_service_id IS NOT NULL AND actor_user_id IS NULL)
        OR (actor_type IN ('SYSTEM', 'UNAUTHENTICATED') AND actor_user_id IS NULL AND actor_service_id IS NULL)
    )
);

CREATE INDEX audit_events_occurred_at_idx ON audit_events (occurred_at DESC);
CREATE INDEX audit_events_actor_idx ON audit_events (actor_type, actor_user_id, occurred_at DESC);
CREATE INDEX audit_events_action_idx ON audit_events (action, occurred_at DESC);
CREATE INDEX audit_events_severity_idx ON audit_events (severity, occurred_at DESC);
CREATE INDEX audit_events_target_idx ON audit_events (target_type, target_id, occurred_at DESC);
CREATE INDEX audit_events_correlation_idx ON audit_events (correlation_id);
