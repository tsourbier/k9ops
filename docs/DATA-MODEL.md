# K9Ops Data Model (MVP Baseline)

**Version:** 1.13.0 | **Status:** Active Baseline

**Project:** K9Ops — Operations under control. Observe. Protect. Maintain.

**Aligns With:** `constitution.md` (v2.2.1), `VISION.md` (v1.8), `DOMAIN-MODEL.md` (v0.14)

**Alignment Note (v1.13.0):** Makes the read-only MVP's external-observability surface match
`VISION.md` §4.3. An `observability_sources` row (§3.9) is a reference to where a Resource's
telemetry lives, not a client that reads it: `connection_secret_ref` and
`last_successful_query_at` are removed rather than left nullable, `enabled` now means "presented"
and `backend_ref`/`resource_selector_json` are described as display metadata. The open question
is recorded in §15 item 9 instead of being answered by a reserved column. `DOMAIN-MODEL.md`
§10.2 now scopes querying to a later phase, and §10.3 records that external alert ingestion
cannot precede Notifications. No other table, column, enum value, identity key, roll-up rule or
state machine is changed.

**Alignment Note (v1.12.0):** States the read-only MVP's dependency position as three testable
invariants in §6.3, so that the deferred dependency-aware roll-up in `DOMAIN-MODEL.md` §3.4 is
expressed in this document as an absence rather than as a note. Consistent with `VISION.md`
§7.5, which separates presenting dependency context (MVP) from computing dependency impact
(`OUT-04`). No table, column, enum value, identity key, roll-up outcome or state machine is
changed: the algorithm already behaved this way and §6.3 now says so explicitly.

**Alignment Note (v1.10.0):** Gives the MVP's SBOM commitment (`VISION.md` `M-18`) a persistence
contract. Adds table `resource_sboms` (§3.16) — an operator-supplied SBOM snapshot carrying
provenance, production time, document digest and a normalized component inventory — plus
`resource_findings.source_sbom_id` so that a finding stays attributable to the snapshot that
established it, and `system_settings.sbom_stale_after_seconds` for freshness. Adds the
`SBOM_INGESTED` audit action and the `RESOURCE_SBOM` audit target type, so that supplying or
superseding evidence is attributable like any other state-changing write. SBOM documents are
evidence about a Resource, not Resources: they get no canonical key and never enter
reconciliation. No existing table, column, enum value, identity key, roll-up rule or state
machine is changed.

**Alignment Note (v1.9.0):** Opens the Check vocabulary to contract-driven, registered Check
kinds, and promotes Certificate to an MVP resource type. `checks.check_type` becomes
`checks.check_kind` (`VARCHAR(64)`), a registry key rather than a closed enumeration, paired with
`checks.contract_version` for the configuration and result contract it conforms to. Adds the
`CERTIFICATE` resource type and `SECURITY` category, the `cert-slot:` canonical key and the
`TLS_CERTIFICATE_EXPIRY` check kind, and retires the certificate candidate contract from §16.1.
No other table, column, enum value, identity key, roll-up rule or state machine is changed.

**Alignment Note (v1.8.0):** Promotes Dashboard Associations from deferred to the read-only MVP,
per `VISION.md` §7 and `DOMAIN-MODEL.md` §10.4. Adds table `dashboard_associations` (§3.15) with
its constraints and indexes; §10 becomes the phase-1 contract note for that table.
Reconciles with `DOMAIN-MODEL.md` v0.9: `FindingSeverity` now cites §11.1 where the domain defines
the scale; `resource_findings` records the per-resource multiplicity ruling (§3.13);
`AggregateHealthStatus` states why it has no `UNREACHABLE`; the ephemeral-resource carve-out cites
§13.1; certificate slot identity is defined in §4.2; §16.4 walkthrough labels and limitations are
corrected against the private references; the `approved_by_user_id` reference is fixed. No table,
column, enum value, identity key, roll-up rule or state machine is changed.

**Alignment Note (v1.7.0):** Adds deferred scenario coverage and candidate contracts in §16.
The existing MVP tables, enums, identity and roll-up rules are unchanged. Certificate resources
in the future model retain stable identity across renewal; issuance history is distinct.

**Alignment Note (v1.6.0):** Reconciles v1.5.0 with decisions taken during the v0.7 domain-model
alignment review. Adds first-class Check duration, multi-finding security/maintenance modelling
with retention, per-resource push-reporting interval resolution, out-of-the-box Kubernetes and
Docker resource types, and a `DB_CONNECTIVITY` check type. Records the MVP representation of
Observations and the deferred status of explicit per-resource capabilities and dependency-aware
roll-up. No existing table, column, enum value, canonical identity key, health roll-up rule or
state machine is removed or semantically changed.

## 1. Purpose & Scope Boundaries

This document defines the persistence contracts and scope boundaries for the K9Ops MVP.
The MVP is read-only with respect to managed infrastructure. High-volume telemetry remains in
dedicated observability backends; this model defines how K9Ops correlates it with resources.

### Storage Conventions

- **Primary Database:** PostgreSQL 16+

- **Schema Migrations:** Flyway (`db/migration/V{N}__{description}.sql`), strictly forward-only in production.

- **Primary Keys:** `UUID` (UUIDv7 generated by the application layer for time-ordered index locality), except the singleton `system_settings` key.

- **Timestamps:** `TIMESTAMPTZ` stored in UTC.

- **Concurrency Control:** Integer `version` column (`@Version` in JPA) on mutable aggregate roots (`users`, `herds`, `herd_environments`, `resources`, `checks`, `observability_sources`, `resource_findings`).

- **Secrets Rule (Constitution Principle II):** Raw credentials, SSH private keys, API tokens, and MFA secrets MUST NEVER be stored in PostgreSQL. Only opaque `secret_ref` URIs (e.g., `openbao://secret/k9ops/hosts/prod-db-01`) are persisted.

- **Telemetry Storage:** Metrics, logs, and traces MUST be stored in dedicated observability backends. PostgreSQL stores source mappings and resource correlation metadata, not high-volume telemetry.

### MVP vs. Deferred Scope

| Included in Read-Only MVP (`data-model.md` v1.13)                                                          | Deferred to Phase 2+ (Do Not Implement Yet)                        |
| ---------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------ |
| Users, service principals, RBAC, MFA metadata and Single-Operator Mode policy                             | Custom dynamic RBAC roles & OIDC external identity mapping         |
| Append-only `audit_events` with controlled retention expiry                                                | Long-term external SIEM / OpenSearch audit streaming               |
| Herds, `herd_environments` and canonical membership (`herd_resources`)                                     | Automated multi-stage release promotion pipelines & config diffing |
| Typed core resources and persistent external identifiers                                                   | User-defined resource and relationship type schemas                |
| Typed MVP relationships with provenance                                                                   | Additional topology inference and relationship types               |
| Resource-scoped scheduled checks and deterministic health roll-up                                          | Herd-, Environment- and relationship-scoped checks                 |
| Non-secret references to dedicated metrics, logs and trace backends: no credentials, no query (§3.9) | Querying a telemetry backend, and dashboard discovery from a provider |
| Resource inventory retirement and reversible lifecycle metadata                                            | State-changing maintenance operations and rollback                |
| Multiple normalized resource findings (security & maintenance) with auto-resolution and configurable retention | Multi-step operation workflow DAGs and policy-driven remediation |
| Per-resource / per-environment / per-herd / global push-reporting interval                                  | Notifications, per-user read state and deduplication (§9) — deferred; incident management is excluded, not deferred (`OUT-01`) |
| Kubernetes resource types (`K8S_CLUSTER`, `K8S_NAMESPACE`, `K8S_NODE`, `K8S_WORKLOAD`, `K8S_POD`), `DOCKER_ENGINE`, and `DB_CONNECTIVITY` check kind | Saved graphical views and presentation overrides (§13)             |
| Manually configured dashboard associations to external observability tools (§3.15)                        | `DEPLOYED_ON`, `COMMUNICATES_WITH`, `EXPOSES` relationship types (§11) |
| Operator-supplied SBOM snapshots with provenance, production time, document digest and normalized component inventory (§3.16) | Component-level advisory matching, feed selection and vulnerability scoring (§16.2) |
| `CERTIFICATE` resource type with slot identity, `TLS_CERTIFICATE_EXPIRY` check and `EXPIRING_CERTIFICATE` findings | Certificate issuer history, cross-endpoint coverage and automated renewal (§16) |
|                                                                                                            | Dependency-aware health roll-up — impact propagation across `resource_relationships` (`OUT-04`; §6.3 invariants) |
|                                                                                                            | Backup domain: systems, policies, jobs, executions, restores (§12) |

Deferred rows are listed so that the domain model's concepts have a named home in this
document. They MUST NOT be implemented before their phase is opened by a SpecKit feature.

Additional deferred concepts:

- **Explicit per-resource capability set** (`DOMAIN-MODEL.md` §7.1). The MVP infers capabilities
  from `management_mode`, configured `checks`, `observability_sources` and presence of
  `secret_ref`. A unified capability model is later-phase.
- **Unified Observations entity** (`DOMAIN-MODEL.md` §8.1). The MVP represents observations
  distributively: `check_results` (probe outcomes), `resources.attributes_json` +
  `last_observed_at` (discovery facts), `observability_sources` (external telemetry
  references). No `observations` table exists in the MVP.
- **Dependency-aware health roll-up.** `DOMAIN-MODEL.md` §3.4 defers it; §8.7's dependency
  clause is the longer-term target. §6.3 in this document states the MVP scope as three
  invariants, so that the absence is testable rather than merely noted.

## 2. Entity-Relationship Overview

MVP entities only. Deferred entities (Notifications, Saved Views, Backup domain) are described
in Sections 9, 13 and 12 and are intentionally absent from this diagram until their phase is
opened.

```mermaid
erDiagram
    USERS ||--o{ AUDIT_EVENTS : acts
    SERVICE_PRINCIPALS ||--o{ AUDIT_EVENTS : acts
    HERDS ||--o{ HERD_ENVIRONMENTS : contains
    HERDS ||--o{ HERD_RESOURCES : groups
    HERD_ENVIRONMENTS o|--o{ HERD_RESOURCES : scopes
    RESOURCES ||--o{ HERD_RESOURCES : belongs
    RESOURCES ||--o{ RESOURCE_IDENTIFIERS : identified_by
    RESOURCES ||--o{ OBSERVABILITY_SOURCES : referenced_by
    RESOURCES ||--o{ CHECKS : checked_by
    CHECKS ||--o{ CHECK_RESULTS : produces
    RESOURCES ||--o{ RESOURCE_FINDINGS : has
    RESOURCE_FINDINGS }o--o| CHECK_RESULTS : sourced_from
    RESOURCES ||--o{ RESOURCE_SBOMS : documented_by
    RESOURCE_FINDINGS }o--o| RESOURCE_SBOMS : established_from
    RESOURCES ||--o{ RESOURCE_RELATIONSHIPS : source
    RESOURCES ||--o{ RESOURCE_RELATIONSHIPS : target
    HERDS ||--o{ DASHBOARD_ASSOCIATIONS : advertised_by
    RESOURCES ||--o{ DASHBOARD_ASSOCIATIONS : advertised_by
```

## 3. Core Tables & Field Contracts

### 3.1 `users`

Represents human operators and administrators. Service/background workers authenticate via scoped service tokens and are not rows in `users`.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `email` | `VARCHAR(255)` | `NOT NULL, UNIQUE` | Normalized lowercase login email |
| `display_name` | `VARCHAR(120)` | `NOT NULL` | Human-readable operator name |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | Argon2id encoded hash |
| `role` | `VARCHAR(32)` | `NOT NULL` | Enum: `ADMIN`, `OPERATOR`, `VIEWER` |
| `mfa_enabled` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Whether TOTP MFA is enrolled and active; privileged accounts must satisfy system policy |
| `mfa_secret_ref` | `VARCHAR(512)` | `NULL` | Secret provider reference for TOTP seed |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Soft-disable flag preserving audit history |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

### 3.2 `system_settings`

Singleton policy configuration row (`id = 1`) controlling global governance switches.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `SMALLINT` | `PK, CHECK (id = 1)` | Enforces single configuration row |
| `single_operator_mode` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Allows requester to self-approve when `TRUE` |
| `mfa_required_for_privileged_roles` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Requires MFA for `ADMIN` and `OPERATOR` accounts |
| `audit_retention_days` | `INTEGER` | `NOT NULL DEFAULT 365` | Audit retention period; expired rows may be removed only by the retention procedure |
| `check_retention_days` | `INTEGER` | `NOT NULL DEFAULT 30` | Retention window for `check_results` |
| `finding_stale_after_seconds` | `INTEGER` | `NOT NULL DEFAULT 86400` | `OPEN` findings not confirmed within this window auto-resolve to `RESOLVED` |
| `finding_retention_days` | `INTEGER` | `NOT NULL DEFAULT 90` | Retention window for non-`OPEN` `resource_findings` before the retention procedure purges them |
| `sbom_stale_after_seconds` | `INTEGER` | `NOT NULL DEFAULT 604800` | Age of an SBOM snapshot's `produced_at` after which it is reported stale (§3.16) |
| `ephemeral_resource_retention_days` | `INTEGER` | `NOT NULL DEFAULT 7` | Absence window after which resource types declared ephemeral (e.g. `K8S_POD`) may be physically removed by the retention procedure |
| `push_reporting_interval_seconds` | `INTEGER` | `NULL` | Global fallback reporting interval for `PUSH_REPORTED` resources; lowest-priority resolution step (§6.1) |
| `execution_log_retention_days` | `INTEGER` | `NULL` | Phase 2+ setting; MUST be configured before maintenance operations are enabled |
| `updated_by_user_id` | `UUID` | `FK -> users(id), NULL` | Last administrator who modified settings |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp of last change (UTC) |

### 3.3 `audit_events`

Immutable, append-only security and operational audit trail (Constitution Principle V).

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `occurred_at` | `TIMESTAMPTZ` | `NOT NULL` | Event timestamp (UTC) |
| `correlation_id` | `VARCHAR(64)` | `NOT NULL` | Request or background job trace ID |
| `actor_type` | `VARCHAR(16)` | `NOT NULL` | Enum: `USER`, `SERVICE`, `SYSTEM` |
| `actor_user_id` | `UUID` | `FK -> users(id), NULL` | Populated only when `actor_type = 'USER'` |
| `actor_service_id` | `UUID` | `FK -> service_principals(id), NULL` | Populated only when `actor_type = 'SERVICE'` |
| `action` | `VARCHAR(64)` | `NOT NULL` | Enum: `AUTH_LOGIN`, `AUTH_FAILED`, `AUTHZ_DENIED`, `POLICY_CHANGED`, `ENVIRONMENT_CHANGED`, `RESOURCE_MUTATED`, `RESOURCE_LIFECYCLE_CHANGED`, `RESOURCE_FINDING_CHANGED`, `SBOM_INGESTED`, `SECRET_ACCESSED`, `AUDIT_RETENTION_PURGED`, `FINDINGS_RETENTION_PURGED`, `OP_REQUESTED`, `OP_APPROVED`, `OP_SELF_APPROVED`, `OP_REJECTED`, `OP_CANCELLED`, `OP_EXECUTED`, `OP_ROLLBACK_STARTED`, `OP_ROLLBACK_FAILED`, `OP_SUCCEEDED`, `OP_FAILED`, `OP_ROLLED_BACK` |
| `target_type` | `VARCHAR(64)` | `NOT NULL` | Entity type (`USER`, `HERD`, `HERD_ENVIRONMENT`, `RESOURCE`, `RESOURCE_FINDING`, `RESOURCE_SBOM`, `OPERATION`, `SYSTEM_POLICY`) |
| `target_id` | `VARCHAR(128)` | `NOT NULL` | Canonical ID of target entity |
| `herd_id` | `UUID` | `FK -> herds(id), NULL` | Operational Herd context if applicable |
| `herd_environment_id` | `UUID` | `NULL` | Environment context; when set, `herd_id` is required and must match its owner |
| `maintenance_operation_id` | `UUID` | `NULL` | Typed operation link; Phase 2 adds an FK to `maintenance_operations` |
| `outcome` | `VARCHAR(16)` | `NOT NULL` | Enum: `SUCCESS`, `DENIED`, `FAILURE` |
| `single_operator_override` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | `TRUE` when separation of duties was bypassed via `single_operator_mode` |
| `details_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Sanitized context (passed through `SecretRedactor` prior to insert) |

**Constraints:**

- `CHECK ((actor_type = 'USER' AND actor_user_id IS NOT NULL AND actor_service_id IS NULL) OR (actor_type = 'SERVICE' AND actor_service_id IS NOT NULL AND actor_user_id IS NULL) OR (actor_type = 'SYSTEM' AND actor_user_id IS NULL AND actor_service_id IS NULL))`
- `CHECK (herd_environment_id IS NULL OR herd_id IS NOT NULL)`
- `FOREIGN KEY (herd_environment_id, herd_id) REFERENCES herd_environments (id, herd_id) ON DELETE RESTRICT`

**Database Enforcement:** A PostgreSQL trigger MUST reject every `UPDATE` and ordinary `DELETE`.
Expired rows MAY be deleted only by the separately authorized retention role after
`audit_retention_days`; the application role MUST NOT have that role or invoke its procedure.
The retention procedure records the purged date range and row count as an
`AUDIT_RETENTION_PURGED` event before deleting expired rows.

### 3.4 `service_principals`

Non-human identities used by workers, schedulers and integrations. Authentication credentials
are managed outside PostgreSQL; only opaque secret references are stored.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `name` | `VARCHAR(120)` | `NOT NULL, UNIQUE` | Human-readable principal name |
| `kind` | `VARCHAR(24)` | `NOT NULL` | Enum: `WORKER`, `SCHEDULER`, `INTEGRATION` |
| `scopes_json` | `JSONB` | `NOT NULL DEFAULT '[]'` | Least-privilege scopes |
| `secret_ref` | `VARCHAR(512)` | `NULL` | Opaque reference to externally managed credentials |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Soft-disable flag |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |

### 3.5 `herds`

Logical operational scope representing an application, service, or platform (`DOMAIN-MODEL.md` §3).

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `slug` | `VARCHAR(100)` | `NOT NULL, UNIQUE` | URL-safe identifier (e.g., `k9ops-self`, `onlinetri`) |
| `name` | `VARCHAR(150)` | `NOT NULL` | Display name |
| `description` | `TEXT` | `NULL` | Operational purpose |
| `is_system_managed` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | `TRUE` for the built-in K9Ops self-observation Herd |
| `push_reporting_interval_seconds` | `INTEGER` | `NULL, CHECK (push_reporting_interval_seconds >= 30)` | Herd-level default reporting interval for `PUSH_REPORTED` resources; overrides `system_settings` |
| `health_status` | `VARCHAR(16)` | `NOT NULL DEFAULT 'UNKNOWN'` | Aggregate enum rolled up from all active environments except `UNREACHABLE_LOCAL`; see Section 6.3 |
| `health_reason` | `TEXT` | `NULL` | Human-readable explanation of current Herd health |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

### 3.6 `herd_environments`

Operational environment partitions within a Herd (`testing`, `staging`, `production`, or temporary preview environments). When a new Herd is created, a default `production` environment (`slug = 'production'`) is automatically provisioned.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `herd_id` | `UUID` | `NOT NULL, FK -> herds(id) ON DELETE CASCADE` | Owning Herd |
| `slug` | `VARCHAR(64)` | `NOT NULL` | Environment slug (e.g., `testing`, `staging`, `production`, `staging-pr-12`) |
| `name` | `VARCHAR(120)` | `NOT NULL` | Display name |
| `kind` | `VARCHAR(24)` | `NOT NULL` | Enum: `TESTING`, `STAGING`, `PRODUCTION`, `CUSTOM` |
| `ephemeral` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | `TRUE` for temporary staging/preview environments |
| `reachability_mode` | `VARCHAR(24)` | `NOT NULL DEFAULT 'DIRECT_REACHABLE'` | Enum: `DIRECT_REACHABLE`, `UNREACHABLE_LOCAL`, `PUSH_REPORTED` |
| `lifecycle_state` | `VARCHAR(24)` | `NOT NULL DEFAULT 'ACTIVE'` | Enum: `ACTIVE`, `ARCHIVED` (set to `ARCHIVED` when ephemeral staging is torn down) |
| `require_staging_validation` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Policy hint for `PRODUCTION` environments indicating changes should be tested in `STAGING` first |
| `push_reporting_interval_seconds` | `INTEGER` | `NULL, CHECK (push_reporting_interval_seconds >= 30)` | Environment-level default reporting interval; overrides Herd and system defaults |
| `health_status` | `VARCHAR(16)` | `NOT NULL DEFAULT 'UNKNOWN'` | Enum: `HEALTHY`, `DEGRADED`, `CRITICAL`, `UNKNOWN` |
| `health_reason` | `TEXT` | `NULL` | Human-readable explanation of environment health |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

**Constraints:**

- `UNIQUE (herd_id, slug)`
- `UNIQUE (id, herd_id)` (referenced by the composite membership foreign key)

### 3.7 `resources`

Canonical infrastructure or logical entity (`DOMAIN-MODEL.md` §4). Shared resources exist once here and link to multiple Herds or Environments via `herd_resources`.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 canonical internal ID |
| `canonical_key` | `VARCHAR(255)` | `NOT NULL, UNIQUE` | Deterministic reconciliation key (see Section 5) |
| `type` | `VARCHAR(32)` | `NOT NULL` | Enum per §4; includes Kubernetes and Docker types |
| `category` | `VARCHAR(32)` | `NOT NULL` | Enum: `PHYSICAL`, `VIRTUAL`, `RUNTIME`, `APPLICATION`, `DATA`, `EXTERNAL`, `SECURITY`, `CONCEPTUAL` |
| `name` | `VARCHAR(150)` | `NOT NULL` | Human-readable label |
| `owner_label` | `VARCHAR(150)` | `NULL` | Administrative owner/team label; descriptive only, NOT an RBAC binding or management authority (`DOMAIN-MODEL.md` §6) |
| `management_mode` | `VARCHAR(24)` | `NOT NULL DEFAULT 'OBSERVE_ONLY'` | Enum: `OBSERVE_ONLY`, `MANAGED`; the only field that grants K9Ops management authority |
| `lifecycle_state` | `VARCHAR(24)` | `NOT NULL DEFAULT 'ACTIVE'` | Enum: `ACTIVE`, `INACTIVE`, `DECOMMISSIONED`; retained independently of discovery presence |
| `secret_ref` | `VARCHAR(512)` | `NULL` | Reference to SSH key / API token in `SecretsProvider` |
| `reporting_interval_seconds` | `INTEGER` | `NULL, CHECK (reporting_interval_seconds >= 30)` | Expected push-reporting cadence for this resource; used only when it is observed through a `PUSH_REPORTED` Environment (§6.1) |
| `attributes_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Typed attributes (e.g., `hostname`, `sshPort`, `sshUser`, `osDistro`, `imageRef`, `url`, `nodeKind`, `slotKind`, `serverName`, `issuer`, `notAfter`) |
| `health_status` | `VARCHAR(16)` | `NOT NULL DEFAULT 'UNKNOWN'` | Resource enum: `HEALTHY`, `DEGRADED`, `CRITICAL`, `UNREACHABLE`, `UNKNOWN` |
| `security_status` | `VARCHAR(24)` | `NOT NULL DEFAULT 'UNKNOWN'` | Enum: `CLEAN`, `VULNERABLE`, `UNKNOWN`; cached aggregate over `resource_findings` (§3.13) |
| `maintenance_status` | `VARCHAR(24)` | `NOT NULL DEFAULT 'UNKNOWN'` | MVP enum: `UP_TO_DATE`, `OUTDATED`, `UNKNOWN`; cached aggregate over `resource_findings` (§3.13); Phase 2 adds `PENDING_MAINTENANCE` |
| `last_observed_at` | `TIMESTAMPTZ` | `NULL` | Timestamp of latest completed check or discovery |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

`security_status` and `maintenance_status` are **cached aggregates** derived from
`resource_findings` (§3.13, §6.2) so that Environment and Herd roll-up stays a single-row read.
They MUST NOT be written directly; only the findings reconciliation path may update them.

### 3.8 `resource_identifiers`

External identifiers and aliases used to reconcile observations with a canonical resource.
Identifier values MUST NOT contain credentials or other secrets.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Canonical resource |
| `provider` | `VARCHAR(64)` | `NOT NULL` | Source system or identifier namespace |
| `identifier_type` | `VARCHAR(48)` | `NOT NULL` | Type such as machine ID, SSH host-key fingerprint, or provider ID |
| `identifier_value` | `VARCHAR(512)` | `NOT NULL` | Normalized non-secret identifier |
| `verification_state` | `VARCHAR(16)` | `NOT NULL DEFAULT 'CANDIDATE'` | Enum: `CANDIDATE`, `VERIFIED`, `RETIRED` |
| `first_seen_at` | `TIMESTAMPTZ` | `NOT NULL` | First discovery time |
| `last_seen_at` | `TIMESTAMPTZ` | `NOT NULL` | Most recent discovery time |
| `verified_at` | `TIMESTAMPTZ` | `NULL` | Explicit verification time |

**Constraints:** `UNIQUE (resource_id, provider, identifier_type, identifier_value)`.
Only `VERIFIED` identifiers are globally unique; enforce this with a partial unique index on
`(provider, identifier_type, identifier_value) WHERE verification_state = 'VERIFIED'`.
Conflicting candidates MUST be reviewed and MUST NOT automatically merge resources.

### 3.9 `observability_sources`

Metadata mapping a canonical resource to telemetry held in a dedicated observability backend.
K9Ops stores no high-volume metric, log, or trace payloads in this table.

In the read-only MVP a source is a **reference**, on the same footing as a Dashboard Association
(§3.15): it records where a Resource's telemetry lives so that an operator can be sent there from
the Resource view (`VISION.md` §4.3, `M-15`). It is not a client. The MVP stores no backend
credentials and issues no backend query, which is why no credential or last-query column exists
below.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Resource represented by the backend data |
| `signal_type` | `VARCHAR(16)` | `NOT NULL` | Enum: `METRICS`, `LOGS`, `TRACES` |
| `backend_type` | `VARCHAR(32)` | `NOT NULL` | Backend family or protocol |
| `backend_ref` | `VARCHAR(512)` | `NOT NULL` | Opaque stream, index, tenant or dataset reference locating this Resource's data within the backend |
| `resource_selector_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Backend labels/attributes an operator would use to select data for this Resource. Stored for display; K9Ops never evaluates it |
| `enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Whether this reference is presented. Disabling hides it without deleting the mapping |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

**Constraints:** `UNIQUE (resource_id, signal_type, backend_type, backend_ref)`.
The backend owns metric/log/trace retention and deletion (`DOMAIN-MODEL.md` §10.2). K9Ops stores
no retention policy of its own and MUST NOT imply that backend data is available beyond what the
backend itself retains. Surfacing each source's effective retention is not a domain requirement
and no retention column exists; a future feature that needs it must define both the requirement
and its persistence.

**No query capability in the MVP.** Correlating a reference is not reading the backend. Granting
this table a client requires a SpecKit feature and a security review, and that feature must add
the credential reference and the last-query timestamp itself, name which Check kind or view issues
the query, and bound it by §3.12's execution boundary and by Constitution Principle II. Until then
`connection_secret_ref` and `last_successful_query_at` are deliberately absent rather than
nullable placeholders: a schema column no code writes is a promise the MVP has not made. Whether
the capability should ever exist is left open in §15 item 9 rather than pre-answered by the schema.

### 3.10 `herd_resources`

Many-to-many membership linking canonical resources to operational Herds and specific Environments without duplication.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 membership identifier |
| `herd_id` | `UUID` | `NOT NULL, FK -> herds(id) ON DELETE CASCADE` | Target Herd |
| `herd_environment_id` | `UUID` | `NULL` | Specific Environment scope (`NULL` means shared across all environments of the Herd) |
| `resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Canonical Resource |
| `role_in_herd` | `VARCHAR(24)` | `NOT NULL DEFAULT 'PRIMARY'` | Enum: `PRIMARY`, `DEPENDENCY`, `SHARED_INFRA` (`DOMAIN-MODEL.md` §3.5) |
| `criticality` | `VARCHAR(16)` | `NOT NULL DEFAULT 'CRITICAL'` | Enum: `CRITICAL`, `IMPORTANT`, `OPTIONAL` (`DOMAIN-MODEL.md` §3.5) |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Set to `FALSE` when an ephemeral environment is archived |
| `added_at` | `TIMESTAMPTZ` | `NOT NULL` | Association timestamp (UTC) |

**Constraints:**

- `UNIQUE NULLS NOT DISTINCT (herd_id, herd_environment_id, resource_id)`
- `FOREIGN KEY (herd_environment_id, herd_id) REFERENCES herd_environments (id, herd_id) ON DELETE CASCADE`
  - This composite foreign key ensures an Environment belongs to the membership's Herd.
  - Its default `MATCH SIMPLE` behavior skips the check when `herd_environment_id` is `NULL`; the separate non-null `herd_id` foreign key still validates the Herd-wide membership.
- Archiving an ephemeral Environment MUST set `active = FALSE` on its bindings rather than physically deleting them (`DOMAIN-MODEL.md` §3.2). Application logic MUST perform this transition; it is not left to the `ON DELETE CASCADE` path, which is reserved for controlled Environment deletion.

### 3.11 `resource_relationships`

Directed graph edges between canonical resources (`DOMAIN-MODEL.md` §5).

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `source_resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Origin resource |
| `target_resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Destination resource |
| `relationship_type` | `VARCHAR(32)` | `NOT NULL` | MVP enum: `HOSTS`, `RUNS`, `CONTAINS`, `DEPENDS_ON`, `ROUTES_TO`, `BACKS`, `REALIZED_BY`; Phase 2 adds `DEPLOYED_ON`, `COMMUNICATES_WITH`, `EXPOSES` (§11) |
| `provenance` | `VARCHAR(24)` | `NOT NULL DEFAULT 'MANUAL'` | Enum: `MANUAL`, `DISCOVERED`, `INFERRED` |
| `metadata_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Edge metadata (ports, protocol, notes) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |

**Constraints:**

- `UNIQUE (source_resource_id, target_resource_id, relationship_type)`

- `CHECK (source_resource_id <> target_resource_id)` (no self-loops)

Physical resource deletion is blocked while relationship rows refer to it. Ordinary retirement changes `resources.lifecycle_state` and preserves relationships; physical deletion is reserved for an explicitly authorized retention or administrative procedure.

### 3.12 `checks` & `check_results`

Configured operational probes and their time-stamped outcomes (`DOMAIN-MODEL.md` §8).

In the MVP a Check is always scoped to exactly one resource (`checks.resource_id` is
`NOT NULL`). Relationship-, Environment- and Herd-scoped Checks are later-phase
(`DOMAIN-MODEL.md` §8.2) and will be added as additional nullable scope columns rather than by
relaxing this constraint. A Check definition, a Check execution and a Check result remain
distinct concepts; `check_results` is the persisted execution outcome.

A Check is scoped to a Resource, not to a Resource *type*. Any Resource may carry any Check kind
whose contract applies to it; there is no fixed resource-type/check-type matrix.

#### `checks`

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Observed resource |
| `check_kind` | `VARCHAR(64)` | `NOT NULL` | Registered check-kind key, e.g. `SSH_HOST_HEALTH`, `HTTP_ENDPOINT`, `TLS_CERTIFICATE_EXPIRY`. An open registry, **not** a database enum: adding or retiring a kind MUST NOT require a schema migration |
| `contract_version` | `SMALLINT` | `NOT NULL DEFAULT 1, CHECK (contract_version >= 1)` | Version of the kind's configuration and result contract this row was validated against |
| `config_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Kind-specific parameters validated against the registered contract, e.g. `unitName`, `expectedStatus`, `timeoutMs`, `engine`, `host`, `port`, `database`, `secretRef`, `warnBelowDays` |
| `interval_seconds` | `INTEGER` | `NOT NULL DEFAULT 300, CHECK (interval_seconds >= 30)` | Polling cadence |
| `enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Active toggle |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

`check_kind` is an open, registered vocabulary. A new kind is added by registering an adapter
and publishing its contract; it MUST NOT require a schema migration. `contract_version` records
which contract the stored configuration was validated against, so that results remain
interpretable after a kind evolves. A check whose recorded `contract_version` is no longer
supported MUST NOT be executed; it records `ERROR` with a summary naming the unsupported version.

A kind MAY declare the Resource types it supports. When it does, configuration for any other
type is rejected at the API boundary; when it does not, the kind is type-agnostic. For example,
`DB_CONNECTIVITY` applies to `DATABASE` resources and its `config_json` carries `engine`, `host`,
`port`, `database` and a `secretRef` URI. Raw credentials MUST NOT appear in `config_json`; only an
opaque secret-provider reference is permitted (§1).

**Check contract.** Every registered kind publishes a versioned contract consisting of a JSON
Schema for `config_json` and a result document. The result document MUST at minimum carry a
status, a human-readable summary, optional metrics and optional findings; the adapter normalises
it into `check_results` and, where present, `resource_findings` (§8, §3.13). The concrete schema
is defined per kind and MUST be specified before that kind is implemented. A result document that
does not satisfy its contract is stored as `ERROR`, never interpreted optimistically.

**Execution boundary (Constitution Principle IV).** A kind is implemented by a platform adapter
selected from the registry. Operators configure a kind and supply data; they do not supply code,
scripts or shell command lines for the control plane to execute. A kind that needs remote
execution uses a fixed, allowlisted, read-only operation whose parameters are validated — never a
user-authored command. Checks MUST be read-only with respect to managed infrastructure (§16.2).

Each registered kind MUST declare in this document whether it is a **health check** (contributes
to `health_status` per §6.2 rule 1) or an **informational check** (contributes only to findings
or metrics).

#### `check_results`

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `check_id` | `UUID` | `NOT NULL, FK -> checks(id) ON DELETE CASCADE` | Parent check |
| `observed_at` | `TIMESTAMPTZ` | `NOT NULL` | Execution completion time (UTC) |
| `duration_ms` | `INTEGER` | `NULL, CHECK (duration_ms >= 0)` | Wall-clock execution duration. `NULL` for results that never started (`SKIPPED`) or could not measure (`ERROR` before timing) |
| `status` | `VARCHAR(16)` | `NOT NULL` | Enum: `PASS`, `WARN`, `FAIL`, `ERROR`, `UNREACHABLE`, `SKIPPED`; normalises to the domain-model result statuses per §8 |
| `summary` | `VARCHAR(500)` | `NOT NULL` | Concise human-readable finding |
| `metrics_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Structured metrics (e.g., `cpuLoad1m`, `diskUsedPct`, `securityUpdatesCount`, `latencyMs`) |
| `raw_excerpt` | `TEXT` | `NULL` | Bounded, secret-redacted diagnostic output (max 4 KB) |
| `execution_location` | `VARCHAR(32)` | `NOT NULL DEFAULT 'CONTROL_PLANE'` | Where the check ran: `CONTROL_PLANE`, `LOCAL_COLLECTOR`, `REMOTE_PROBE`, `EXTERNAL_ENDPOINT` (`DOMAIN-MODEL.md` §8.4, §8.6) |

**Index:** `CREATE INDEX idx_check_results_check_observed ON check_results (check_id, observed_at DESC);`

### 3.13 `resource_findings`

Normalized, per-item security and maintenance findings. A resource may hold multiple concurrent
findings of different severity, relevance and remediation state (`DOMAIN-MODEL.md` §11). A finding
always belongs to exactly one resource: a condition affecting several resources is stored as one
row per resource, correlated by `fingerprint` (§11 ruling). Each finding also cites the evidence
that established it — a Check result or an SBOM snapshot (§3.16). Raw
aggregate counts remain available in `check_results.metrics_json`; this table is the durable,
per-item record used for prioritisation and retention.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Affected canonical resource |
| `dimension` | `VARCHAR(16)` | `NOT NULL` | Enum: `SECURITY`, `MAINTENANCE` |
| `kind` | `VARCHAR(48)` | `NOT NULL` | Enum: `OS_SECURITY_UPDATE`, `OS_UPDATE`, `VULNERABILITY`, `OUTDATED_VERSION`, `EXPIRING_CERTIFICATE`, `CONFIG_DRIFT`, `UNSUPPORTED_SOFTWARE` |
| `severity` | `VARCHAR(16)` | `NOT NULL DEFAULT 'MEDIUM'` | Enum: `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`, `INFO` |
| `status` | `VARCHAR(16)` | `NOT NULL DEFAULT 'OPEN'` | Enum: `OPEN`, `RESOLVED`, `DISMISSED`, `SUPERSEDED` |
| `dedup_key` | `VARCHAR(255)` | `NOT NULL` | Stable key so re-discovery updates a finding instead of duplicating it (e.g. `pkg:openssl:CVE-2024-XXXX`) |
| `source_check_id` | `UUID` | `FK -> checks(id) ON DELETE SET NULL, NULL` | Check that produced the finding |
| `source_result_id` | `UUID` | `FK -> check_results(id) ON DELETE SET NULL, NULL` | Result that first produced or last confirmed it |
| `source_sbom_id` | `UUID` | `FK -> resource_sboms(id) ON DELETE SET NULL, NULL` | SBOM snapshot the finding was established against, when the evidence came from a supplied document (§3.16) |
| `first_seen_at` | `TIMESTAMPTZ` | `NOT NULL` | First detection |
| `last_seen_at` | `TIMESTAMPTZ` | `NOT NULL` | Most recent confirmation |
| `resolved_at` | `TIMESTAMPTZ` | `NULL` | Set when `status` leaves `OPEN` |
| `details_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Finding detail, remediation hint, external references. Secret-redacted before insert |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

**Constraints:**

- Partial unique index: `CREATE UNIQUE INDEX uq_resource_findings_open_dedup ON resource_findings (resource_id, dimension, dedup_key) WHERE status = 'OPEN';`
  A resolved finding does not block a re-occurrence; the new occurrence creates a new row so
  that history is preserved.
- `CHECK ((status = 'OPEN' AND resolved_at IS NULL) OR (status <> 'OPEN' AND resolved_at IS NOT NULL))`
- `CHECK (last_seen_at >= first_seen_at)`

**Evidence attribution.** A finding cites its evidence whenever the evidence is retained: a Check
result (`source_check_id` / `source_result_id`) or an SBOM snapshot (`source_sbom_id`). The
columns are nullable because not every source has either — an integration or discovery path may
report a condition directly. Such a finding MUST record its external reference in
`details_json` instead, and MUST NOT be recorded with no identifiable origin at all
(`DOMAIN-MODEL.md` §11). This is a write-path rule rather than a table constraint, so that a
new evidence kind does not require a migration.

**Discard mechanism (bounded growth):**

1. **Stale auto-resolution.** A scheduled reconciliation marks any `OPEN` finding whose
   `last_seen_at` is older than `system_settings.finding_stale_after_seconds` as `RESOLVED`
   with `resolved_at = now()`, emitting `RESOURCE_FINDING_CHANGED`.
2. **Retention purge.** A separately authorised retention procedure deletes non-`OPEN` findings
   whose `resolved_at` is older than `system_settings.finding_retention_days`, emitting
   `FINDINGS_RETENTION_PURGED` with the purged date range and row count — the same pattern as
   the audit-retention procedure (§3.3). The application role MUST NOT have that role or
   invoke its procedure.
3. **Dismissal.** An authorised user may transition a finding to `DISMISSED` (e.g. accepted
   risk); dismissed findings follow the same retention path.

**Indexes:**

- `CREATE INDEX idx_resource_findings_resource_status ON resource_findings (resource_id, status);`
- `CREATE INDEX idx_resource_findings_last_seen ON resource_findings (last_seen_at) WHERE status = 'OPEN';`

### 3.14 `maintenance_operations` (Phase 2+; not in the MVP)

Future human-controlled, allowlisted infrastructure mutations (`constitution.md` Principle III & IV).

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `herd_id` | `UUID` | `FK -> herds(id) ON DELETE SET NULL, NULL` | Optional Herd context |
| `herd_environment_id` | `UUID` | `NULL` | Target Environment; when set, `herd_id` is required and must match its owner |
| `target_resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Target resource (must have `management_mode = 'MANAGED'`) |
| `operation_type` | `VARCHAR(48)` | `NOT NULL` | Allowlisted Enum: `INSPECT_PACKAGES`, `APPLY_SECURITY_UPDATES`, `RESTART_SYSTEMD_UNIT`, `RESTART_CONTAINER` |
| `parameters_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Strictly schema-validated parameters (no arbitrary shell commands) |
| `idempotency_key` | `VARCHAR(128)` | `NOT NULL, UNIQUE` | Client-generated key; same key and payload returns the existing operation, changed payload is rejected |
| `rollback_plan_json` | `JSONB` | `NULL` | Typed, validated compensating action; never arbitrary shell input |
| `validated_by_operation_id` | `UUID` | `FK -> maintenance_operations(id) ON DELETE SET NULL, NULL` | Optional link to a prior `SUCCEEDED` operation in `STAGING` proving pre-production validation |
| `status` | `VARCHAR(24)` | `NOT NULL` | Enum: `REQUESTED`, `APPROVED`, `EXECUTING`, `VERIFYING`, `ROLLING_BACK`, `SUCCEEDED`, `FAILED`, `ROLLED_BACK`, `REJECTED`, `CANCELLED` |
| `requested_by_user_id` | `UUID` | `NOT NULL, FK -> users(id)` | Actor who requested the operation |
| `requested_at` | `TIMESTAMPTZ` | `NOT NULL` | Request timestamp (UTC) |
| `approved_by_user_id` | `UUID` | `FK -> users(id), NULL` | Actor who approved the operation |
| `approved_at` | `TIMESTAMPTZ` | `NULL` | Approval timestamp (UTC) |
| `self_approved` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | `TRUE` only if approved by requester under `single_operator_mode` |
| `timeout_seconds` | `INTEGER` | `NOT NULL DEFAULT 300, CHECK (timeout_seconds BETWEEN 10 AND 3600)` | Hard execution timeout |
| `started_at` | `TIMESTAMPTZ` | `NULL` | Execution start timestamp (UTC) |
| `finished_at` | `TIMESTAMPTZ` | `NULL` | Execution completion timestamp (UTC) |
| `rollback_started_at` | `TIMESTAMPTZ` | `NULL` | Rollback start timestamp (UTC) |
| `rollback_finished_at` | `TIMESTAMPTZ` | `NULL` | Rollback completion timestamp (UTC) |
| `verification_status` | `VARCHAR(16)` | `NOT NULL DEFAULT 'PENDING'` | Enum: `PENDING`, `PASSED`, `FAILED`, `SKIPPED` |
| `execution_log_redacted` | `TEXT` | `NULL` | Secret-redacted execution output |
| `rollback_log_redacted` | `TEXT` | `NULL` | Secret-redacted rollback output |
| `failure_reason` | `TEXT` | `NULL` | Diagnostic failure or abort reason |
| `rollback_failure_reason` | `TEXT` | `NULL` | Diagnostic failure or abort reason for rollback |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

**Constraints:**

- `CHECK (herd_environment_id IS NULL OR herd_id IS NOT NULL)`
- `FOREIGN KEY (herd_environment_id, herd_id) REFERENCES herd_environments (id, herd_id) ON DELETE RESTRICT`

**Database Invariants (`CHECK` Constraints):**

1. Approval required before execution:

   ```sql
   CHECK (
     status IN ('REQUESTED', 'REJECTED', 'CANCELLED')
     OR (approved_by_user_id IS NOT NULL AND approved_at IS NOT NULL)
   )
   ```

2. The database enforces approver/requester consistency. The application service MUST verify
   `system_settings.single_operator_mode = TRUE` before setting `self_approved`, and MUST audit
   the override.

   ```sql
   CHECK (
     approved_by_user_id IS NULL
     OR approved_by_user_id <> requested_by_user_id
     OR self_approved = TRUE
   )
   ```

3. If `self_approved = TRUE`, `approved_by_user_id` MUST equal `requested_by_user_id`; approval
   identity and timestamp MUST either both be set or both be NULL.

   ```sql
   CHECK (NOT self_approved OR (approved_by_user_id IS NOT NULL AND approved_by_user_id = requested_by_user_id)),
   CHECK ((approved_by_user_id IS NULL) = (approved_at IS NULL))
   ```

### 3.15 `dashboard_associations`

Contextual links from a Herd or a resource to a dashboard owned by an external observability
platform. K9Ops stores the association only; it never stores dashboard definitions or telemetry
(`DOMAIN-MODEL.md` §10.4). Contract rules: §10.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `display_name` | `VARCHAR(200)` | `NOT NULL` | Operator-facing label |
| `provider` | `VARCHAR(32)` | `NOT NULL` | Observability platform family, e.g. `GRAFANA` |
| `external_url` | `VARCHAR(1024)` | `NULL` | Link target opened in a browser |
| `external_identifier` | `VARCHAR(256)` | `NULL` | Provider-native dashboard identifier (uid, slug, numeric id) |
| `herd_id` | `UUID` | `NULL, FK -> herds(id) ON DELETE CASCADE` | Herd scope |
| `resource_id` | `UUID` | `NULL, FK -> resources(id) ON DELETE CASCADE` | Resource scope |
| `parameters_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Non-secret contextual variables (env, region, filters) |
| `description` | `TEXT` | `NULL` | Free-text note |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp (UTC) |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Optimistic lock version |

**Constraints:**

- `CHECK (external_url IS NOT NULL OR external_identifier IS NOT NULL)` — an association must be
  resolvable to a real dashboard.
- `CHECK (herd_id IS NOT NULL OR resource_id IS NOT NULL)` — an association must have a scope.

**Indexes:**

- `CREATE INDEX idx_dashboard_associations_herd ON dashboard_associations (herd_id);`
- `CREATE INDEX idx_dashboard_associations_resource ON dashboard_associations (resource_id);`

`parameters_json` MUST NOT contain credentials, tokens or any other secret; secrets are
referenced through `secret_ref` URIs (§1). Discovery of dashboards from an observability
provider is later-phase; the MVP accepts manually configured associations only.

### 3.16 `resource_sboms`

Operator-supplied Software Bill of Materials snapshots, attached to a Resource (`VISION.md` `M-18`;
`DOMAIN-MODEL.md` §11). An SBOM is **evidence about** a Resource, not a Resource: it has no
`canonical_key`, never enters reconciliation (§5) and is never discovered by K9Ops. The MVP accepts
documents produced by the operator's own tooling and stores only the association, the provenance
and a normalized component inventory.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PK` | UUIDv7 identifier |
| `resource_id` | `UUID` | `NOT NULL, FK -> resources(id) ON DELETE RESTRICT` | Documented resource |
| `format` | `VARCHAR(24)` | `NOT NULL` | Enum: `CYCLONEDX_JSON`, `SPDX_JSON` |
| `spec_version` | `VARCHAR(16)` | `NOT NULL` | Format version as declared by the document, e.g. `1.5`, `2.3` |
| `source` | `VARCHAR(128)` | `NOT NULL` | Producing tool or pipeline as reported, e.g. `syft-1.9`, `trivy-0.50`, `ci-build-4711` |
| `produced_at` | `TIMESTAMPTZ` | `NOT NULL` | Time the document declares it was produced (UTC) |
| `ingested_at` | `TIMESTAMPTZ` | `NOT NULL` | Time K9Ops accepted the document (UTC) |
| `document_digest` | `CHAR(64)` | `NOT NULL` | Lowercase SHA-256 of the accepted document, identifying the snapshot |
| `component_count` | `INTEGER` | `NOT NULL DEFAULT 0, CHECK (component_count >= 0)` | Number of entries in `components_json` |
| `components_json` | `JSONB` | `NOT NULL DEFAULT '[]'` | Normalized component inventory: `purl`, `name`, `version`, `ecosystem`, `supplier`, `licenses`. The raw document is not persisted |
| `superseded_at` | `TIMESTAMPTZ` | `NULL` | Set when a newer snapshot becomes current for the Resource |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp (UTC) |

**Constraints:**

- `UNIQUE (resource_id, document_digest)` — re-submitting an identical document is idempotent.
- `CREATE UNIQUE INDEX uq_resource_sboms_current ON resource_sboms (resource_id) WHERE superseded_at IS NULL;`
  — at most one current snapshot per Resource.
- `CHECK (produced_at <= ingested_at + INTERVAL '24 hours')` — a producing host's clock may lead
  the control plane by less than a day; a larger skew means the declared timestamp cannot be
  relied on as a snapshot time and the document MUST be rejected rather than accepted with a
  misleading `produced_at`.

**Indexes:**

- `CREATE INDEX idx_resource_sboms_resource ON resource_sboms (resource_id);`

**Freshness.** A snapshot is current while `superseded_at IS NULL` and
`now() - produced_at <= system_settings.sbom_stale_after_seconds` (§3.2). Staleness is computed,
never stored, so that changing the setting re-evaluates every snapshot at once. Freshness is
measured from `produced_at`, not `ingested_at`: re-uploading an old document does not make it
fresh. Wherever findings derived from a snapshot are presented, a stale snapshot MUST be visible
as such — its findings still describe a real composition, but an older one.

**Vulnerability provenance.** The MVP does not match components against an advisory database.
The conclusion that a component is vulnerable arrives as evidence from outside K9Ops — an
operator-supplied result or a registered integration — and K9Ops' contribution is to keep that
conclusion attached to the affected Resource, the component it names (`dedup_key`, §3.13) and the
snapshot that declared it (`source_sbom_id`). Component-level matching, feed selection and
scoring are later-phase (§16.2, `VISION.md` `OUT-07`).

**Ingestion.** A submitted document is untrusted input: parsing MUST be bounded (byte size,
nesting depth, component count) and MUST NOT execute or resolve anything the document declares.
Accepting a snapshot, and superseding the previous one, each emit an `SBOM_INGESTED` audit event
naming the actor and the Resource (§3.3). Redaction rules apply unconditionally
(`constitution.md` Principle II); a document that cannot be normalized into the `components_json`
shape is rejected outright rather than partially stored.

## 4. Domain Enumerations Reference

- **`UserRole`**: `ADMIN` (full control + policy settings), `OPERATOR` (create/edit resources, request/approve ops), `VIEWER` (read-only access).

- **`EnvironmentKind`**: `TESTING` (local/dev validation), `STAGING` (pre-production validation, often ephemeral), `PRODUCTION` (live workload), `CUSTOM`.

- **`ReachabilityMode`**:
  - `DIRECT_REACHABLE`: K9Ops actively probes the environment over the network (SSH/HTTP/exporters).
  - `UNREACHABLE_LOCAL`: Environment resides on an isolated/local workstation unreachable from K9Ops; active network probes are skipped cleanly without triggering failure alerts.
  - `PUSH_REPORTED`: Environment submits status asynchronously rather than accepting inbound probes.

- **`EnvironmentLifecycleState`**: `ACTIVE`, `ARCHIVED`.

- **`ResourceType`** (with category mapping):

  | Type | Category | Notes |
  | ---- | -------- | ----- |
  | `HOST` | `PHYSICAL` or `VIRTUAL` | Bare-metal or virtual server |
  | `CONTAINER` | `RUNTIME` | Docker/Podman/OCI container instance (non-Kubernetes) |
  | `SERVICE` | `APPLICATION` | Systemd unit, process, or application service |
  | `DATABASE` | `DATA` | Database engine instance |
  | `EXTERNAL_ENDPOINT` | `EXTERNAL` | SaaS, API, or third-party endpoint |
  | `CERTIFICATE` | `SECURITY` | Stable certificate use/slot (`DOMAIN-MODEL.md` §4.2); the issued certificate is observed state, not a separate Resource |
  | `CONCEPTUAL` | `CONCEPTUAL` | Logical component pending implementation |
  | `K8S_CLUSTER` | `VIRTUAL` | Logical Kubernetes cluster (API server + nodes) |
  | `K8S_NODE` | `VIRTUAL` | Kubernetes node; carry underlying nature in `attributes_json.nodeKind` (`physical` / `virtual`) |
  | `K8S_NAMESPACE` | `RUNTIME` | Namespace isolation boundary within a cluster |
  | `K8S_WORKLOAD` | `RUNTIME` | Deployment, StatefulSet, DaemonSet, Job, CronJob — the **logical** Kubernetes service |
  | `K8S_POD` | `RUNTIME` | Ephemeral runtime instance; subject to §5 ephemeral policy |
  | `DOCKER_ENGINE` | `RUNTIME` | Container host runtime (Docker daemon) |

- **`ResourceLifecycleState`**:
  - `ACTIVE`: in service and eligible for ordinary inventory and observation.
  - `INACTIVE`: intentionally not currently in service; retained and excluded from active operations.
  - `DECOMMISSIONED`: explicitly retired; retained for historical reference and excluded from active operations. Authorized lifecycle changes can reactivate it without changing its canonical identity.

- **`ManagementMode`**: `OBSERVE_ONLY` (rejects all `maintenance_operations` at domain & API boundary), `MANAGED`.

- **`ResourceHealthStatus`**: `HEALTHY`, `DEGRADED`, `CRITICAL`, `UNREACHABLE`, `UNKNOWN`.

- **`AggregateHealthStatus`**: `HEALTHY`, `DEGRADED`, `CRITICAL`, `UNKNOWN`. There is deliberately no
  aggregate `UNREACHABLE`: an Environment or Herd cannot be unreachable, only insufficiently
  observed. Resource `UNREACHABLE` contributes as `UNKNOWN` to Environment and Herd roll-ups, and
  reachability is reported as a separate per-resource fact (`DOMAIN-MODEL.md` §8.7).

- **`Criticality`** (`herd_resources.criticality`; `DOMAIN-MODEL.md` §3.5): `CRITICAL`, `IMPORTANT`, `OPTIONAL`.

- **`HerdRole`** (`herd_resources.role_in_herd`; `DOMAIN-MODEL.md` §3.5): `PRIMARY`, `DEPENDENCY`,
  `SHARED_INFRA`. Orthogonal to `Criticality`: a resource can be a `PRIMARY` member of one Herd and
  `SHARED_INFRA` in another, and a `SHARED_INFRA` membership is not evidence of shared management
  authority.

- **`SecurityStatus`**: `CLEAN`, `VULNERABLE`, `UNKNOWN`. Non-security updates affect `MaintenanceStatus`, not security status.

- **`MaintenanceStatus`**: MVP values are `UP_TO_DATE`, `OUTDATED`, `UNKNOWN`; Phase 2 adds `PENDING_MAINTENANCE`.

- **`FindingDimension`**: `SECURITY`, `MAINTENANCE`.

- **`FindingKind`**: `OS_SECURITY_UPDATE`, `OS_UPDATE`, `VULNERABILITY`, `OUTDATED_VERSION`, `EXPIRING_CERTIFICATE`, `CONFIG_DRIFT`, `UNSUPPORTED_SOFTWARE`.

- **`FindingSeverity`** (`DOMAIN-MODEL.md` §11.1): `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`, `INFO`. Independent of `ResourceHealthStatus`, of criticality (`§3.5`) and of notification severity.

- **`FindingStatus`**: `OPEN`, `RESOLVED`, `DISMISSED`, `SUPERSEDED`.

- **`CheckResultStatus`**: `PASS`, `WARN`, `FAIL`, `ERROR`, `UNREACHABLE`, `SKIPPED`. Normalises to the domain-model result statuses `Passed`, `Warning`, `Failed`, `Unknown` per §8.

- **`ExecutionLocation`**: `CONTROL_PLANE`, `LOCAL_COLLECTOR`, `REMOTE_PROBE`, `EXTERNAL_ENDPOINT`. A monitoring location is distinct from an Environment (`DOMAIN-MODEL.md` §8.6); it records where a Check actually ran, not where the target lives.

- **`RelationshipProvenance`**: `MANUAL` (declared by a user), `DISCOVERED` (reported by an integration), `INFERRED` (derived from observations or configuration). Provenance is retained for every relationship (`DOMAIN-MODEL.md` §5.3).

- **`SbomFormat`**: `CYCLONEDX_JSON`, `SPDX_JSON`. The format and its declared `spec_version` are recorded with each snapshot (§3.16); a document whose format or version is not supported is rejected, never coerced into a supported one.

## 5. Canonical Identity & Reconciliation Rules

To prevent duplicate resources when discovering across SSH, Docker, or multiple Herds/Environments (`DOMAIN-MODEL.md` §4.2 & §13), every resource MUST compute a deterministic `canonical_key`:

Alternate identifiers MUST be persisted in `resource_identifiers`. Only verified identifiers
participate in automatic reconciliation; conflicting candidates require explicit review and
MUST NOT merge resources automatically. A new hostname, machine ID, or host-key fingerprint
can become an alias of the existing canonical resource after verification.

Discovery absence alone MUST NOT delete a resource, its memberships, or its relationships, and MUST NOT mark it `DECOMMISSIONED`. It may make observation freshness stale, but MUST preserve `last_observed_at` as the last successful observation. Any lifecycle-state change requires an explicit, authorized action and an audit event with action `RESOURCE_LIFECYCLE_CHANGED`. Physical deletion is not an ordinary lifecycle transition and MUST be limited to a controlled retention or administrative procedure. The ephemeral-resource policy below is the only carve-out and is itself a controlled retention procedure.

| Resource Type | Canonical Key Format | Example | Reconciliation Behavior |
|---|---|---|---|
| `HOST` | `host:machine-id:{sha256_of_etc_machine_id}` (fallback `host:ssh-fp:{sha256_host_key}`) | `host:machine-id:9f86d081...` | Upserts existing host even if IP or DNS changes |
| `CONTAINER` | `container:{host_canonical_key}:{logical_service_name}` | `container:host:machine-id:9f86...:prosite-web` | Uses Compose/Kamal service label so container recreation updates runtime ID in `attributes_json` without creating a duplicate resource |
| `SERVICE` | `service:{host_canonical_key}:{unit_or_process_name}` | `service:host:machine-id:9f86...:nginx.service` | Matches systemd unit on canonical host |
| `DATABASE` | `db:{host_canonical_key}:{engine}:{instance_or_db_name}` | `db:host:machine-id:9f86...:mysql:onlinetri` | Unique per host + engine + database name |
| `EXTERNAL_ENDPOINT` | `ext:{scheme}://{lowercase_host}:{port}{normalized_path}` | `ext:https://api.deepseek.com:443/` | Shared across Herds/Environments without duplication |
| `CERTIFICATE` | `cert-slot:{uuid_or_user_slug}` | `cert-slot:api-edge` | Identity is the slot, never the issuance: renewal, reissue or key rotation updates observed attributes without changing the key. Endpoints and hostnames are recorded in `resource_identifiers` |
| `CONCEPTUAL` | `concept:{uuid_or_user_slug}` | `concept:customer-portal` | Refined via `REALIZED_BY` edges |
| `K8S_CLUSTER` | `k8s:cluster:{sha256_of_cluster_uid}` (fallback `k8s:cluster:{api_server_url}`) | `k8s:cluster:9f86d081...` | Stable across API server re-addressing when UID is available |
| `K8S_NODE` | `k8s:node:{cluster_canonical_key}:{node_uid}` | `k8s:node:k8s:cluster:9f86...:3f2e...` | Node re-registration with a new UID is a new node; the old one ages out via the ephemeral policy |
| `K8S_NAMESPACE` | `k8s:ns:{cluster_canonical_key}:{namespace}` | `k8s:ns:k8s:cluster:9f86...:onlinetri` | Namespace re-creation with the same name is the same canonical resource |
| `K8S_WORKLOAD` | `k8s:workload:{cluster_canonical_key}:{namespace}:{kind}:{name}` | `k8s:workload:k8s:cluster:9f86...:prosite:Deployment:web` | The **logical service**; survives pod churn |
| `K8S_POD` | `k8s:pod:{cluster_canonical_key}:{namespace}:{pod_uid}` | `k8s:pod:k8s:cluster:9f86...:prosite:5c7b...` | Ephemeral runtime instance; subject to the policy below |
| `DOCKER_ENGINE` | `docker:engine:{host_canonical_key}:{engine_id}` | `docker:engine:host:machine-id:9f86...:a1b2...` | One engine per host; engine reinstall with a new ID requires verification |

**Ephemeral resource policy (`K8S_POD`, future ephemeral types).** Pods are runtime instances,
not logical services; the logical service is the owning `K8S_WORKLOAD`. Pod absence from
discovery does not immediately affect the workload's canonical identity. However, pods
accumulate, so an explicit ephemeral-retention procedure — scoped to resource types declared
ephemeral — physically deletes pods absent for longer than
`system_settings.ephemeral_resource_retention_days` (default 7) and records
`RESOURCE_LIFECYCLE_CHANGED` per deletion. This is the one carve-out from the
"no auto-delete on discovery absence" rule (`DOMAIN-MODEL.md` §13.1) and is limited to resource
types explicitly declared ephemeral.

**Certificate identity and issuance.** A `CERTIFICATE` resource represents a stable certificate
use/slot, not an issued certificate (`DOMAIN-MODEL.md` §4.2). Renewal, reissue or key rotation
MUST NOT create a new resource: the current issuance is observed state. Its SHA-256 fingerprint,
issuer, serial, validity window and subject alternative names are recorded in `attributes_json`;
the endpoints or secret-store paths it serves are recorded in `resource_identifiers`. A single
issued certificate may occupy several slots, and one slot may be served on several endpoints; the
slot remains the identity in both cases. Certificate observations MUST NOT include private keys.
Prior issuance is retained through `check_results` rather than a separate issuance table; issuer
history and cross-endpoint coverage remain later-phase (§16).

**SBOM snapshots are evidence, not resources.** A `resource_sboms` row (§3.16) documents a
Resource; it has no canonical key, is never reconciled and never becomes a Resource of its own.
Duplicate submissions are suppressed by `UNIQUE (resource_id, document_digest)`, and a newer
snapshot supersedes the previous one for the same Resource instead of replacing it, so findings
established against an earlier composition stay attributable.

## 6. Health & Security Roll-Up Rules

Operational health, security status, and maintenance status remain strictly independent dimensions (`DOMAIN-MODEL.md` §8.7).

### 6.1 Reachability & Check Staleness Rule

1. If a resource belongs **only** to `UNREACHABLE_LOCAL` or `ARCHIVED` environments, scheduled active network probes MUST NOT run against it; if triggered manually, they record `status = 'SKIPPED'` with summary `"Target environment is unreachable by design"`. Such a resource's `health_status` remains `UNKNOWN` — an intentionally unreachable Environment MUST NOT produce a false `CRITICAL` incident (`DOMAIN-MODEL.md` §3.4, §8.7).

2. Resources whose `lifecycle_state` is `INACTIVE` or `DECOMMISSIONED` are excluded from scheduled checks and active health roll-ups; their historical observations and relationships remain available.

3. For an enabled check on an `ACTIVE`, `DIRECT_REACHABLE` resource, an absent latest result or a result older than `check.interval_seconds * 2` evaluates as `UNKNOWN` (missing or stale telemetry).

4. For `PUSH_REPORTED` environments, a report is stale when it exceeds twice the **resolved reporting interval** (`DOMAIN-MODEL.md` §3.2). Resolution order, first non-NULL wins:

   1. `resources.reporting_interval_seconds`
   2. `herd_environments.push_reporting_interval_seconds` for the `PUSH_REPORTED` Environment(s) through which the resource reports (if several, the **shortest** interval wins — the most conservative staleness test)
   3. `herds.push_reporting_interval_seconds`
   4. `system_settings.push_reporting_interval_seconds`
   5. If no interval is resolvable, staleness is undeterminable and the resource evaluates as `UNKNOWN` (never `HEALTHY`).

   Unexpected failed reachability checks still use `UNREACHABLE`; intentionally unreachable local Environments remain `SKIPPED`/`UNKNOWN`.

### 6.2 Resource Status Computation

1. **`health_status`**:
   - No enabled checks or all latest checks `SKIPPED` -> `UNKNOWN`.
   - Any health check (`SSH_HOST_HEALTH`, `SYSTEMD_UNIT_STATUS`, `DOCKER_CONTAINER_STATUS`, `HTTP_ENDPOINT`, `DB_CONNECTIVITY`) is `FAIL` -> `CRITICAL`.
   - Any health check is `WARN` -> `DEGRADED`.
   - If no check is `FAIL` or `WARN`, any health check is `UNREACHABLE` -> resource `health_status = 'UNREACHABLE'`.
   - Any health check is `ERROR`, `SKIPPED`, or stale -> `UNKNOWN` (unless another check is `CRITICAL`, `DEGRADED`, or `UNREACHABLE`).
   - All active non-skipped health checks are `PASS` -> `HEALTHY`.

2. **`security_status` & `maintenance_status`** are cached aggregates over `resource_findings`
   (§3.13). Raw aggregate counts from `APT_SECURITY_UPDATES` and future sources remain in
   `check_results.metrics_json`; the findings reconciliation path is the only writer of these
   two columns.

   - If there is no current successful source result (or it is stale, `ERROR` or `SKIPPED`)
     **and** no `OPEN` finding exists, both statuses are `UNKNOWN`. Missing data is never
     treated as zero.
   - **`security_status`:**
     - Any `OPEN` finding with `dimension = SECURITY` -> `VULNERABLE`.
     - Otherwise, fresh successful source and no `OPEN` SECURITY finding -> `CLEAN`.
   - **`maintenance_status`:**
     - Any `OPEN` finding with `dimension = MAINTENANCE` -> `OUTDATED`.
     - Otherwise, fresh successful source and no `OPEN` MAINTENANCE finding -> `UP_TO_DATE`.
   - In Phase 2, if a `MANAGED` operation is currently `REQUESTED`, `APPROVED`, `EXECUTING`,
     `VERIFYING`, or `ROLLING_BACK` on the resource -> `PENDING_MAINTENANCE`.

   A resource may therefore be `VULNERABLE` with several concurrent findings of differing
   severity; severity is expressed per finding, not in the aggregate enum. The aggregate
   answers "does this need attention?", the findings answer "why and how urgently?".

### 6.3 Environment & Herd Health Aggregation (`DOMAIN-MODEL.md` §3.4)

Roll-up in the read-only MVP uses **active membership criticality only** and does **not**
traverse `resource_relationships`. Dependency-aware health assessment (`DOMAIN-MODEL.md` §8.7)
is a later-phase capability, consistent with `DOMAIN-MODEL.md` §3.4.

Three invariants hold for every health computation in the MVP. A specification, query or API
that violates one of them is wrong regardless of how plausible its output looks:

1. **No Resource's `health_status` incorporates the health of another Resource.** A consumer
   is never degraded because its dependency is. Dependency context is presented — the
   dependency appears in the topology with its own health — not propagated. A Check on the
   consumer may legitimately observe that the consumer cannot use its dependency; that is the
   consumer's own evidence and the intended way to answer the question, not a propagation.
2. **`resource_relationships` is never read by a health aggregation.** A dependency reaches an
   Environment or Herd only when it holds its own `herd_resources` row, evaluated by that row's
   `criticality`. `role_in_herd` describes the nature of the participation and does not
   contribute to the arithmetic.
3. **No stored value represents "dependency health".** There is no column, table, cache or API
   field for it; the MVP exposes the fact by placing a Resource's own health next to the
   Resources that rely on it.

Invariant 2 is the one most likely to be broken by accident, typically by adding a recursive
walk over dependencies into `herd_environments.health_status`. That is `OUT-04` work and
requires this phase to be opened here first, not merely a query change.

1. **Per-Environment Health (`herd_environments.health_status`):**
   - If `lifecycle_state = 'ARCHIVED'` or `reachability_mode = 'UNREACHABLE_LOCAL'` -> `UNKNOWN`.
   - Evaluated across active rows in `herd_resources` matching that `herd_environment_id` (plus Herd-wide rows where `herd_environment_id IS NULL`), joined to resources whose `lifecycle_state = 'ACTIVE'`:
     - 0 active resources -> `UNKNOWN`.
     - Any resource with `criticality = 'CRITICAL'` is `CRITICAL` -> Environment is `CRITICAL`.
     - Any resource with `criticality = 'CRITICAL'` is `DEGRADED`, `UNKNOWN`, or `UNREACHABLE`, OR any resource with `criticality = 'IMPORTANT'` is `CRITICAL` or `DEGRADED`, OR any resource with `criticality = 'OPTIONAL'` is `CRITICAL` or `DEGRADED` -> Environment is `DEGRADED`.
     - If there is no `CRITICAL` or `DEGRADED` result but any `IMPORTANT` or `OPTIONAL` resource is `UNKNOWN` or `UNREACHABLE`, Environment is `UNKNOWN`.
     - Otherwise -> `HEALTHY`. `OPTIONAL` resources never make an Environment `CRITICAL`.

2. **Top-Level Herd Health (`herds.health_status`):**
   - All `ACTIVE` environments except `UNREACHABLE_LOCAL` contribute, including `TESTING`, `STAGING`, `PRODUCTION`, and `CUSTOM`; archived and intentionally unreachable environments do not.
   - The highest-severity contributing state determines the roll-up (`CRITICAL > DEGRADED > UNKNOWN > HEALTHY`). `PRODUCTION` is prioritized when selecting the primary explanation, but its health MUST NOT mask a more severe state in another reachable Environment.
   - If no environment contributes, Herd health is `UNKNOWN`.

## 7. Maintenance Operation State Machine (Phase 2+)

```
REQUESTED -> APPROVED -> EXECUTING -> VERIFYING -> SUCCEEDED
    |            |           |            |
    |            |           |            +-- failed verification with rollback plan -> ROLLING_BACK
    |            |           +-- failure/timeout with rollback plan -> ROLLING_BACK
    |            |           +-- failure/timeout without rollback -> FAILED
    |            +-- cancel before execution -> CANCELLED
    +-- reject -> REJECTED
    +-- cancel -> CANCELLED

ROLLING_BACK -> ROLLED_BACK (rollback succeeds)
ROLLING_BACK -> FAILED (rollback fails)
```

`FAILED` means the operation failed without a successful rollback. `ROLLED_BACK` means the
compensating action completed successfully; it does not imply that the original operation
succeeded. Rollback plans are typed and validated before execution, and rollback output is
redacted and retained under the execution-log retention policy.

### Mapping to the Domain Maintenance Lifecycle (`DOMAIN-MODEL.md` §11)

The domain model describes maintenance as an eight-step lifecycle. The state machine above
implements steps 4–8; steps 1–3 are read-only and produce no operation row.

| Domain step | Persistence |
|---|---|
| 1. Discover and inspect | Discovery + `resources` / `resource_identifiers` (§5) |
| 2. Identify outdated or vulnerable resources | `resources.security_status`, `resources.maintenance_status` (§6.2) |
| 3. Assess impact and remediation options | Read-only; no persisted operation |
| 4. Plan maintenance (optionally validate in `staging`) | `maintenance_operations` row created in `REQUESTED`; `validated_by_operation_id` links a staging validation |
| 5. Obtain required approval | `APPROVED` / `REJECTED`; separation of duties per guardrail 3 |
| 6. Execute controlled operations | `EXECUTING` |
| 7. Verify the result | `VERIFYING` -> `SUCCEEDED` / `ROLLING_BACK` / `FAILED` |
| 8. Record the outcome and any recovery action | `ROLLED_BACK` / `FAILED` plus the `audit_events` trail |

The existence of a vulnerability or an available update does not authorise an operation; a
`maintenance_operations` row is always required and always audited.

### Mandatory Domain Guardrails

1. **Pre-condition on Request:** Target resource MUST have `management_mode = 'MANAGED'`. Attempting to create an operation for an `OBSERVE_ONLY` resource fails with `422 Unprocessable Entity` and emits an `AUTHZ_DENIED` audit event.

2. **Environment & Reachability Guardrails:**
   - Operations targeting an `ARCHIVED` environment are rejected (`422 Unprocessable Entity`).
   - Operations targeting an `UNREACHABLE_LOCAL` environment cannot be dispatched to a remote SSH worker (`422 Unprocessable Entity`).
   - If `herd_environment_id` refers to a `PRODUCTION` environment with `require_staging_validation = true` and `validated_by_operation_id IS NULL`, the UI/API MUST surface an explicit warning (and optionally block unless an `ADMIN` overrides).

3. **Approval Separation:** By default, `approved_by_user_id == requested_by_user_id` throws `SeparationOfDutiesViolationException` (`403 Forbidden`). When `system_settings.single_operator_mode == true`, self-approval succeeds, sets `self_approved = true`, and writes an `OP_SELF_APPROVED` audit event with `single_operator_override = true`.

4. **Allowlisted Parameters:** Each `operation_type` validates `parameters_json` against a strict JSON schema before persistence (e.g., `RESTART_SYSTEMD_UNIT` requires `unit` matching `^[a-zA-Z0-9_.@-]+\.service$`).

5. **Post-Execution Verification:** After command exit `0`, the worker immediately re-runs the relevant health/package check on the target resource before transitioning to `SUCCEEDED`.

## 8. Check Result Normalisation (`DOMAIN-MODEL.md` §8.5)

The domain model defines four normalised Check result statuses. The persistence layer stores a
finer-grained transport-level outcome so that diagnostics are not lost. The mapping is fixed and
MUST be applied wherever a result is presented or rolled up.

| `check_results.status` | Domain result status | Meaning |
|---|---|---|
| `PASS` | `Passed` | The check ran and the observed state is within tolerance. |
| `WARN` | `Warning` | The check ran and the observed state is outside tolerance but not failing. |
| `FAIL` | `Failed` | The check ran and the observed state is a failure. |
| `ERROR` | `Unknown` | The check could not produce a trustworthy observation (probe error, malformed output). |
| `SKIPPED` | `Unknown` | The check did not run (unreachable-by-design environment, disabled check). |
| `UNREACHABLE` | `Unknown` | The target did not respond. Retained as a distinct stored value because an unexpected `Unreachable` is operationally different from `Unknown`, but it contributes to roll-ups as `Unknown` (`DOMAIN-MODEL.md` §3.4, §8.7). |

Rules:

1. `ERROR`, `SKIPPED` and `UNREACHABLE` MUST NOT be presented to users as `Passed` or `Failed`.
2. A stale result (per §6.1) normalises to `Unknown` regardless of its stored status.
3. Integrations MAY extend the stored vocabulary; any new value MUST declare which of the four
   domain statuses it normalises to.
4. `check_results` is an operational snapshot. It does not replace time-series metrics, logs or
   traces, which remain in their dedicated backends (§1).

## 9. Notifications (Phase 2+; not in the MVP)

`DOMAIN-MODEL.md` §9 defines Notifications as a first-class concept. The MVP does not persist
them. The reserved shape below records the contract so that later work does not invent a
conflicting one. The inbox is deferred work, not a non-goal; `OUT-01` excludes incident
management (`VISION.md` §7.5), which is why nothing below models escalation.

| Concept | Reserved shape |
|---|---|
| `notifications` | `id` (UUIDv7), `severity` (`INFORMATION`, `WARNING`, `CRITICAL`), `lifecycle_state` (`OPEN`, `ACKNOWLEDGED`, `RESOLVED`), `title`, `body`, `source_type`, `source_id` (nullable), `herd_id` (nullable), `dedup_key`, `first_seen_at`, `last_seen_at`, `resolved_at`, `version` |
| `notification_read_states` | `notification_id`, `user_id`, `read_at` — per-user read state, independent of lifecycle |

Rules carried over from the domain model:

1. Reading, acknowledging and resolving are three distinct actions; read state MUST NOT be
   derived from `lifecycle_state`.
2. Notification severity is independent of resource health and MUST NOT be computed from it.
3. A Notification MAY exist without a resolvable resource association (`source_id` nullable).
4. Deduplication and correlation are progressive; `dedup_key` is the MVP-compatible hook.
5. K9Ops is not an incident-management system; Notifications do not model escalation policies
   (`VISION.md` §9). No delivery-channel table is reserved, because no current objective
   promises external delivery.

## 10. Dashboard Associations (Phase 1 — MVP)

`DOMAIN-MODEL.md` §10.4 defines a Dashboard Association as a *reference* to an external
dashboard, never a dashboard implementation and never a duplicate of a resource.

Column contract: §3.15. Rules:

1. At least one of `external_url` or `external_identifier` MUST be present.
2. A Herd may have many associations; a resource may have its own. Both scopes may coexist.
3. `parameters_json` holds contextual variables only. It MUST NOT contain credentials, tokens or
   any other secret; secrets are referenced through `secret_ref` URIs (§1).
4. The MVP accepts manually configured URLs only; discovery of dashboards from an observability
   provider is later-phase.

## 11. Deferred Relationship Types (Phase 2+)

`DOMAIN-MODEL.md` §5.2 defines ten relationship types. The MVP persists seven. The remaining
three are reserved and MUST NOT be added to `resource_relationships.relationship_type` before
their phase is opened:

| Type | Direction / meaning |
|---|---|
| `DEPLOYED_ON` | A deployable artefact is deployed onto a host or runtime. |
| `COMMUNICATES_WITH` | Two resources exchange traffic without a strict dependency direction. |
| `EXPOSES` | A resource exposes an interface, port or endpoint to consumers. |

User-defined relationship types remain out of scope (`DOMAIN-MODEL.md` §5.2). Provenance
(`MANUAL`, `DISCOVERED`, `INFERRED`) applies to every type, including the deferred ones.

## 12. Backup Domain (Phase 2+; not in the MVP)

`DOMAIN-MODEL.md` §12 defines the backup domain as a first-class long-term concept. K9Ops
integrates with existing backup solutions rather than implementing its own engine. The MVP
persists nothing here; the reserved shape records the distinctions the domain model requires.

| Concept | Reserved shape |
|---|---|
| `backup_systems` | `id`, `name`, `product`, `management_mode`, `observability_source_id` (nullable) |
| `backup_policies` | `id`, `backup_system_id`, `name`, `schedule_description`, `retention_description`, `enabled` |
| `backup_sources` | `id`, `backup_policy_id`, `resource_id` — the resources and data a policy protects |
| `backup_destinations` | `id`, `backup_policy_id`, `resource_id` (nullable), `external_identifier` |
| `backup_jobs` | `id`, `backup_policy_id`, `name`, `enabled` |
| `backup_executions` | `id`, `backup_job_id`, `started_at`, `finished_at`, `status`, `bytes_written`, `diagnostics_summary` |
| `restore_operations` | `id`, `backup_execution_id`, `requested_by_user_id`, `status`, `started_at`, `finished_at` |
| `restore_verifications` | `id`, `restore_operation_id`, `verified_at`, `outcome`, `evidence_summary` |

Rules:

1. Backup health MUST NOT be inferred solely from the health of the source or destination
   resources; it is derived from backup executions and verification outcomes.
2. A successful backup execution does not imply recoverable data. Only a restore verification
   establishes recoverability.
3. Backup policies and executions MUST be associated with the resources and data they protect.
4. Restore operations are state-changing and therefore follow the same authorization, approval,
   allowlisting and audit rules as maintenance operations (§7).

## 13. Saved Graphical Views (Phase 2+; not in the MVP)

`DOMAIN-MODEL.md` §14.3 defines saved graphical views as projections over canonical resources,
never copies of them.

| Concept | Reserved shape |
|---|---|
| `saved_views` | `id` (UUIDv7), `herd_id`, `name`, `perspective`, `filters_json`, `layout_json`, `abstraction_level`, `visibility` |

Rules:

1. A view references canonical resources and relationships by identifier. It MUST NOT duplicate
   resource attributes or relationships.
2. Presentation overrides (icons, colours, grouping, expanded/collapsed state) live in
   `layout_json` and MUST NOT alter identity, relationships or health.
3. `perspective` records which projection the view represents (application architecture,
   infrastructure topology, network topology, runtime topology, dependency topology,
   environment comparison, operational overview, maintenance/security overview).

## 14. Domain Model Cross-References

The following domain-model rules are already enforced by this document and are listed here so
that reviewers can trace them without re-deriving the mapping.

| Domain model rule | Enforced in |
|---|---|
| Herds are not ownership boundaries; resources may be shared across Herds | `herd_resources` unique on `(herd_id, herd_environment_id, resource_id)`; `owner_label` is descriptive only |
| Environments are change-control boundaries with a reachability posture | `herd_environments.kind`, `reachability_mode`, `lifecycle_state` |
| `UNREACHABLE_LOCAL` environments do not contribute to Herd health | §6.1 rule 1, §6.3 rule 2 |
| Unexpected `Unreachable` is distinct from `Unknown` but rolls up as `Unknown` | §6.2 rule 1, §8 |
| Resource lifecycle is independent of health and discovery presence | `resources.lifecycle_state`; §6.1 rule 2 |
| Temporary discovery absence must not delete or decommission a resource | §5 reconciliation rules |
| Lifecycle changes require explicit authorized action and are audited | `audit_events.action = 'RESOURCE_LIFECYCLE_CHANGED'` |
| Ownership, responsibility and management authority stay separate | `resources.owner_label` (descriptive) vs `management_mode` (authority) |
| Capabilities are determined per resource instance, not per type | `resources.management_mode`; §7 guardrail 1; explicit capability set deferred (§1) |
| Health, security and maintenance are independent dimensions | `resources.health_status`, `security_status`, `maintenance_status`; §6.2 |
| A resource may have multiple findings of different severity | `resource_findings` (§3.13); retention via `system_settings.finding_*` |
| A finding must remain attributable to the evidence that established it | `resource_findings.source_check_id` / `source_result_id` / `source_sbom_id`; freshness in §3.16 |
| No configured checks does not mean healthy | §6.2 rule 1 (`UNKNOWN`) |
| Missing or stale information is never silently treated as healthy | §6.1 rules 3–4 |
| Check definition, execution and result are distinct | §3.12 |
| Broad execution location kind is retained | `check_results.execution_location`; specific location and perspective are deferred (§16) |
| Relationship provenance is retained | `resource_relationships.provenance` |
| Self-observation uses a system-managed Herd of the same shape as user Herds | `herds.is_system_managed` |
| Secrets never appear in tables, logs or audit events | §1 storage conventions; `secret_ref` only |
| Maintenance is an eight-step lifecycle, not a single action | §7 mapping table; `maintenance_operations` |
| A vulnerability or available update does not authorise an operation | §7 guardrail 1 (`management_mode = 'MANAGED'`) |
| Notifications are deferred; severity, lifecycle and per-user read state are separate | §9 |
| Dashboard associations are references, not dashboard implementations | §10 |
| External observability is reference-only in the MVP: no credentials, no query | §3.9 (no credential or last-query column); §3.15; `DOMAIN-MODEL.md` §10.2 |
| Backup health is not inferred from source/destination health | §12 |
| Saved views are projections, not copies of canonical resources | §13 |
| Observations are not necessarily raw telemetry and may originate from many sources | MVP representation is distributed: `check_results` + `resources.attributes_json`/`last_observed_at` + `observability_sources`; no unified table (deferred, §1) |
| Relevance and impact inform roll-up | `herd_resources.criticality`; `DOMAIN-MODEL.md` §3.5 |
| Ephemeral runtime instances must not become new logical services | `K8S_WORKLOAD` is the logical service; `K8S_POD` ephemeral policy (§5) |
| Push-reported staleness uses a declared interval | §6.1 rule 4 (interval resolution order) |
| Dependency-aware health is later-phase | §6.3 invariants (no cross-Resource incorporation, no relationship traversal, no stored dependency health); `OUT-04` |

## 15. Open Questions

1. **Observability source effective retention** (§3.9). Closed as out of scope: retention
   display is not a domain requirement (`DOMAIN-MODEL.md` §10.2) and this document persists no
   retention policy. Reopen only through a spec that states the requirement first.

2. **`K8S_NODE` category.** This document maps `K8S_NODE` to `VIRTUAL` and carries the
   underlying nature in `attributes_json.nodeKind` (`physical` / `virtual`). The alternative
   (default `PHYSICAL` with `nodeKind = virtual`) is functionally equivalent; the VIRTUAL
   choice avoids overloading `PHYSICAL` for a type that is frequently virtualised.

3. **`DOCKER_ENGINE` as a first-class type.** Included in the MVP `ResourceType` enum because
   the ProSite and Ping validation scenarios require explicit Docker runtime observation.
   Reconsidered if later scenarios show that treating the engine as a `HOST` attribute is
   sufficient.

4. **Finding retention defaults.** `finding_stale_after_seconds = 86400` (24 h),
   `finding_retention_days = 90`, `ephemeral_resource_retention_days = 7`. These are
   proposals; the values can be tuned once operational data is available.

5. **Finding severity vocabulary.** Resolved. `DOMAIN-MODEL.md` §11.1 now defines the scale
   (`CRITICAL / HIGH / MEDIUM / LOW / INFO`) as the domain vocabulary, independent of resource
   health, of criticality and of authorisation. Notifications use their own delivery severity
   (`INFORMATION / WARNING / CRITICAL`); the two are deliberately distinct and neither translates
   automatically into the other.

6. **Deferred scenario contracts** (§16). Exact storage and queue identities, monitoring-location
   persistence, certificate issuance history, per-dimension finding coverage, and the threshold
   and retention policies for new integrations require feature specifications before implementation.
   No decision to add those features to the MVP is implied.

7. **SBOM freshness window** (§3.16). `sbom_stale_after_seconds = 604800` (7 days) is a proposal
   derived from a typical CI cadence, not from operational data. The window applies to
   `produced_at`, so re-uploading an old document does not make it fresh. A stale snapshot is
   still stored and its findings still counted; only their currency is qualified.

8. **SBOM documents vs. inventories** (§3.16). The MVP stores a normalized component inventory
   and a digest, not the submitted document. Re-deriving an inventory from a stored document, or
   attesting the document's own signature or provenance chain, would need the raw document
   retained and a decision about its storage cost and sensitivity. Not decided here.

9. **Whether K9Ops should ever query an observability backend** (§3.9). The read-only MVP
   stores references and holds no credentials, so the question is open rather than answered in
   the negative. If a future spec wants a Check to evaluate a backend query, that spec must decide
   the credential scope, the query allowlist and the read-only bound; §3.9 deliberately leaves no
   column behind that would let the capability appear without those decisions.

## 16. Reference-Scenario Coverage and Deferred Contracts

The three reference scenarios exercise capabilities beyond the MVP. The following is a
requirements and gap map, not an extension of MVP enums, tables or roll-up rules. Candidate
shapes are not migration-ready schemas; each requires a SpecKit feature and security review
before implementation. No live infrastructure has been checked by this analysis.

| Scenario need | Current coverage | Remaining limitation / later-phase contract |
|---|---|---|
| Traditional web stack, separate applications, services and databases | `HOST`, `SERVICE`, `DATABASE`, `CONCEPTUAL`, resource checks and relationships | A `SERVICE` can represent a logical application as well as a process; its existing host-based canonical key limits portability. A dedicated web-application type and host-independent identity are candidates, not MVP types. |
| Inventory before discovery | Conceptual resources and manual entry | A `HOST` still requires a physical/virtual category and a machine-ID or SSH-key-based canonical key. An unknown host nature or identity cannot be honestly represented as a `HOST` under the current contract; a provisional identity and later reconciliation need a feature decision. |
| Shared host or external service across Herds | One canonical resource, `herd_resources`, membership criticality and relationship provenance | Sharing requires a verified identity; unrelated domains or endpoint paths must not be presumed identical. The MVP rolls up active memberships, not dependency edges. |
| Certificates and manually managed renewal | `CERTIFICATE` resource type, `TLS_CERTIFICATE_EXPIRY` check and `EXPIRING_CERTIFICATE` finding kind | Issuer history, cross-endpoint coverage and automated renewal remain later-phase; the MVP records the current issuance as observed state. |
| DNS, SPF, DKIM, DMARC and MTA-STS | HTTP checks can observe a published policy; generic resources can record non-secret context | No DNS zone or record check, DMARC ingestion, or dedicated mail-auth finding kind. DNS publication, policy and actual mail authentication are separate evidence. |
| Container runtime and database availability | `DOCKER_ENGINE`, `CONTAINER`, `DATABASE`, `DOCKER_CONTAINER_STATUS`, `DB_CONNECTIVITY` | Running is not readiness; the database may be private to the host or container network. MVP does not specify a routable, identity-bearing executor for checks against it. |
| Storage capacity, mount identity and durability | Non-secret paths and mount metadata may be recorded as attributes | No storage/volume type, mount or filesystem identity, capacity or integrity check. Neither a mount nor an existing volume establishes backup or data presence. |
| Background work and queue durability | Container/process checks can observe liveness | No queue-progress, pending-age, failure-count or durability check. A healthy idle queue is not a stalled queue. |
| External API, anti-bot and mail integration | External endpoint and HTTP checks provide limited reachability evidence | Authenticated application journeys, SMTP acceptance and confirmed delivery are distinct and unsupported; no green integration status follows from a generic endpoint response. |
| Image, deployment and schema drift | Findings can represent `OUTDATED_VERSION` or `CONFIG_DRIFT` when a trustworthy source exists | No prescribed comparison producer, release/migration history or deployment-state integration. Deployment-time dependencies do not automatically imply a runtime dependency. |
| Backup freshness and restore evidence | Backup concepts are reserved in §12 | Backup domain is deferred. SSH, TCP, file timestamps or local persistence do not establish successful backup or recoverability. Unknown evidence remains unknown. |
| Probe perspective | `check_results.execution_location` stores a broad location kind | It does not identify a particular probe, its network perspective or the executor used for `localhost` and private targets. Multiple network viewpoints require future contracts. |
| Notifications and external dashboards | Dashboard associations are MVP (§3.15, §10); notifications are deferred, and §9 defines nothing | Notifications are not available in the MVP; findings must not be represented as already implemented notifications. Dashboard links and telemetry source references are operator-configured references only, never live integrations: no credential is held and nothing is queried (§3.9). |

### 16.1 Candidate resource and identity contracts

Certificate is no longer a candidate: it is an MVP resource type, defined in §4 and §5.

- **DNS zone:** A future zone identity must be scoped by the authoritative DNS context as well
  as a normalized zone name, so private/split-horizon zones with the same name do not merge.
  Record checks need an explicit resolver or authoritative-server perspective. A wildcard DNS
  name or certificate must not be assumed to cover an apex or unrelated hostname.
- **Storage:** Future inventory must distinguish a logical volume or data store, its backing
  filesystem/device and consumer-specific mounts. Bind mounts can share a filesystem; volumes
  can move between hosts. Their identity, mount history and relationships must not be inferred
  solely from path strings. Capacity checks must measure the filesystem backing the intended
  path, not a container overlay. A successful mount or capacity check does not prove data
  identity, backup freshness or restoreability.
- **Queue and worker:** A future logical queue and its worker(s) must be distinguishable from
  their backing database or broker and from container instances. Record evidence about
  persistence separately from liveness; do not model one unrelated database as realizing a
  broker. Queue naming, identity and support for multiple workers and queues require a feature
  specification.

### 16.2 Candidate check and finding contracts

The following are candidate capabilities, not values of the MVP `check_kind` registry or `FindingKind`
enums:

| Capability | Required distinction |
|---|---|
| TCP, SMTP and delivery checks | TCP reachability does not prove protocol authentication, provider acceptance or recipient delivery. Delivery testing requires a controlled recipient and explicit side-effect policy. |
| TLS certificate and DNS record checks | The MVP covers presented-certificate expiry only (`TLS_CERTIFICATE_EXPIRY`). Hostname coverage, chain validation, trust-anchor choice and resolver perspective remain candidate. Normalize multi-value DNS records and preserve resolver perspective; a wrong DNS answer need not cause every HTTP probe to fail. |
| Software/version and deployment comparison | Compare trustworthy observed versions or image digests against explicitly configured expectations; versions need ecosystem-aware comparison. Findings do not by themselves change operational health. |
| Component-level advisory matching | The MVP relates externally produced vulnerability conclusions to a `resource_sboms` snapshot (§3.16); it does not itself match components against an advisory database. Choosing a feed, pinning its version, defining the matching rule and scoring prioritisation (`VISION.md` `OUT-07`) must be specified before implementation. An unmatched component is not evidence of safety. |
| Storage capacity, mount integrity and file freshness | Evaluate the intended backing filesystem, mount and expected data separately; file age is not proof of backup completion. |
| Worker and queue progress | Measure available evidence such as heartbeat, oldest pending work, failures and progress over a defined window. No pending work must not be interpreted as a stalled worker. |
| Authenticated integration and journey checks | Identify consumer, provider, credentials by secret reference, and the verified capability; endpoint reachability is not successful application use. |
| DMARC aggregate ingestion | Record source and reporting period; deduplicate overlapping reports and findings by stable source/condition identity. Authentication failures, policy disposition and delivery are different facts. Missing or late reports are unknown, not zero failures. |

Future check definitions must specify subject, authorized execution route, actual monitoring
location, timeouts and expected evidence. A host-side check may assess a service or private database
without changing the subject to the host or exposing a port. A future execution record must
identify the specific location and perspective as well as the existing broad location kind;
how locations and routes are persisted is unresolved. Existing MVP checks and results do not
yet guarantee this distinction.

Checks MUST be genuinely read-only with respect to managed infrastructure, not merely use an
HTTP `GET`: a request can write data or enqueue work. Synthetic jobs, emails, paid provider calls,
report acknowledgement/deletion and any other side effect are outside the read-only MVP and
require explicit authorization and a separately specified controlled-operation workflow.
Adapters must use least privilege, bounded input and output, strict validation and redaction;
no credentials, tokens, private keys, message contents or user conversation data belong in
configuration, results, findings, logs or audit records.

Finding sources must distinguish a fresh, successful assessment for each relevant dimension
from absent or stale evidence. A clean result for one dimension cannot establish another is
clean. The SBOM snapshot rule in §3.16 is the MVP instance of this principle: freshness is
computed from `produced_at` and shown rather than assumed. The current §3.13 time-only stale auto-resolution policy cannot establish that an
infrequent or missing source actually recovered; in particular, it cannot support daily or
late mail reports as proof of resolution. Before such sources are implemented, specify
source-aware confirmation, freshness, reopening and retention behavior without interpreting
missing reports as success. Existing MVP behavior remains unchanged until that specification.

### 16.3 Health and scenario interpretation

- Health, security and maintenance remain independent (§6.2). Informational failures can open
  findings but do not by themselves change resource health. `UNKNOWN` is not a clean finding
  assessment and no-check resources do not become `HEALTHY` through neighboring checks.
- In MVP roll-up, `OPTIONAL` failures can still degrade an Environment (§6.3). Assigning
  `OPTIONAL` does not exclude a deployment-only dependency from roll-up. Represent unassessed
  dependencies honestly; configurable roll-up exclusion or separate deployment/capability
  assessments require a later feature.
- A boot/HTTP check, a SQL connection, queue progress, mail acceptance and end-to-end delivery
  establish different claims. An application can pass a basic check while a user journey is
  broken; per-journey health and dependency propagation are not implemented by §6.3.
- Per-resource checks are the MVP boundary. Relationship-scoped checks, multi-perspective
  execution and synthetic journeys remain deferred, as do backups, even when a reference
  scenario describes their desired outcome. Dashboard associations are MVP but stay
  operator-configured references (§3.15).

### 16.4 Walkthrough traceability

These assessments refer to the walkthrough letters in the private reference documents. They
describe model coverage, not verified live status. **Partial** means some inventory or
observations fit but the stated outcome is not fully supported by the MVP.

| Reference walkthrough | Assessment | Limitation |
|---|---|---|
| OnlineTri A — certificate expiry and renewal | Supported | Certificate slot resource, expiry check and expiry finding are in the MVP; issuance history and renewal remain later-phase. |
| OnlineTri B — DNS mismatch | Partial | Endpoint checks and dependencies exist, but DNS record assessment and dependency propagation do not. |
| OnlineTri C — mail authentication reports | Not supported | No report ingestion or mail-auth finding; late or missing reports cannot establish recovery. |
| OnlineTri D — application version | Partial | Informational findings exist, but no software-version check or authoritative version source is specified. |
| OnlineTri E — backup | Not supported | Host reachability and timestamps cannot establish backup success or restoreability; §12 is deferred. |
| Ping A — public application unreachable | Partial | HTTP and host checks fit, but unexpected `UNREACHABLE` contributes as `UNKNOWN`, not automatically `CRITICAL`. |
| Ping B — database running but unusable | Partial | Container status and direct database connectivity fit; application-to-database access and private execution route are not guaranteed. |
| Ping C — generation stops | Not supported | Container liveness cannot establish queue progress or an end-to-end generation. |
| Ping D — one provider degraded | Partial | Separate endpoints and membership criticalities fit; per-provider capability impact and conditional dependency roll-up are deferred. |
| Ping E — anti-bot verification unavailable | Partial | Endpoint reachability is not proof of actual verification. |
| Ping F — mail not delivered | Not supported | No SMTP acceptance or recipient-delivery evidence. |
| Ping G — host or storage loss | Partial | Host health can be assessed; storage, backups and recoverability are not established. |
| Ping H — deployment or migration failure | Not supported | No deployment or migration history integration. |
| ProSite A — site unreachable | Partial | Host, container and HTTP checks fit; a public endpoint result does not automatically set a separate application resource's health. |
| ProSite B — database-backed pages fail | Partial | A safe HTTP assertion may detect a symptom; database identity, schema and private-network execution lack defined contracts. |
| ProSite C — uploads, thumbnails and gallery archives stop moving | Not supported | Worker liveness does not establish queue progress or durability; the reference's `thumbnail_status` count is a genuine progress signal but no producer for it exists in the MVP. |
| ProSite D — storage fills | Not supported | No backing-filesystem capacity or mount check. |
| ProSite E — mail does not arrive | Not supported | Worker progress, SMTP acceptance and delivery require separate evidence. |
| ProSite F — document rendering fails | Partial | An explicitly safe HTTP assertion may detect a failure, but rendering quality and application side effects need their own evidence. |
| ProSite G — the self-unban page stops working | Partial | The cross-Herd endpoint and the shared resource are representable, and a per-resource finding surfaces in both Herds. No HMAC-signature verification exists, and the ban-lifting POST must never be exercised by a check. |
| ProSite H — a deploy is blocked, or the worker drifts | Partial | Findings can hold known drift, but no image-comparison, release-gate or migration producer exists. |
| ProSite I — stale security export | Not supported | Service liveness does not establish export freshness; no file-freshness check exists. |