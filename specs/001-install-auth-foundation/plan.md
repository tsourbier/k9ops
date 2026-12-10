# Implementation Plan: Install, Bootstrap and User Authentication

**Branch**: `001-install-auth-foundation` | **Date**: 2026-12-10 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-install-auth-foundation/spec.md`

## Summary

Deliver the K9Ops identity foundation as one vertical slice: a deployable modular-monolith application, an interactive CLI installer that creates the first administrator without any default credential, local email/password authentication with Argon2id, server-side sessions, `ADMIN`/`OPERATOR`/`VIEWER` authorization, user lifecycle management, TOTP MFA for privileged roles, initial system policy, and an append-only redacted audit trail. The feature adds no inventory, checks, notifications or maintenance operations.

The technical approach is deliberately conservative: PostgreSQL is the system of record, the backend is a Java 21 / Spring Boot modular monolith with package-enforced layer boundaries, the front end is a Vue 3 + TypeScript SPA, the installer is a CLI entry point that uses the same application services and database, and secrets are isolated behind a `SecretsProvider` port with an OpenBao adapter for production and a local AES-GCM adapter for development and CI.

## Technical Context

**Language/Version**: Java 21 LTS (backend and CLI); TypeScript 5.x with Vue 3.5+ (front end); Bash, YAML and Helm for deployment.

**Primary Dependencies**: Spring Boot 3.5+ (pin the current stable Java 21-compatible line at implementation), Spring Security, Spring Data JDBC and `JdbcClient`, Flyway, PostgreSQL JDBC, Bouncy Castle (Argon2id), a vetted RFC 6238 TOTP library, Jackson, Bean Validation, Micrometer, springdoc/OpenAPI tooling, JUnit 5, AssertJ, Testcontainers, ArchUnit, Vitest, Vue Test Utils, Playwright, Gitleaks and Trivy in CI.

**Storage**: PostgreSQL 16+ as the only application datastore. Flyway forward-only migrations. Server-side sessions, login-throttle counters, users, system policy and audit events are persisted in PostgreSQL. Raw passwords, session tokens, TOTP seeds and other secrets are never stored there.

**Testing**: Deterministic JUnit 5 unit tests, Testcontainers PostgreSQL integration tests for persistence/migrations/authorization/audit flows, ArchUnit boundary tests, Spring Boot slice and full-context tests, Vue/Vitest unit tests, Playwright end-to-end tests against a Compose deployment, and negative security tests for every denied path.

**Target Platform**: Linux containers (amd64 and arm64), Docker Compose on a single VPS or workstation, Kubernetes 1.28+ via Helm for production behind a TLS Ingress or reverse proxy, plus a separate evaluation-only Helm bundle for a first Kubernetes look. Modern evergreen browsers for the SPA.

**Project Type**: Web application — modular-monolith backend, SPA front end, and a CLI installer/administrative recovery entry point in the same deployable image.

**Performance Goals**: Sign-in p95 under 500 ms including Argon2id verification; authenticated API p95 under 200 ms excluding password hashing; initial page interactive under 2 s on a LAN; 100 concurrent authenticated users; audit queries over 100k events under 500 ms using indexed filters.

**Constraints**: Argon2id with OWASP-aligned parameters; `HttpOnly`, `Secure`, `SameSite=Strict` session cookies in production, with an explicitly enabled, loopback-bound development exception; production TLS termination at the edge with HSTS; no plaintext secrets in database, logs, audit, shell history or process arguments; append-only audit enforced by database trigger; no remote execution or state-changing operations against managed infrastructure; forward-only migrations; non-root containers, read-only root filesystems where possible, explicit CPU/memory requests and limits, liveness/readiness probes; ArchUnit-enforced layer boundaries; deterministic tests with no live production dependencies.

**Scale/Scope**: Self-hosted small-team deployments: up to 100 human users, about 1,000 sessions per day, 10,000 login attempts per day and up to 1 million audit events per year. The feature covers seven prioritized user stories and approximately ten UI views.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | How the plan satisfies it |
|---|---|---|
| I. Open Source & Operator Sovereignty | Apache 2.0; self-hosted; no mandatory SaaS | The application, CLI, Compose and Helm assets are Apache 2.0 and self-hosted. OpenBao and PostgreSQL are self-hosted. No external identity or email provider is required. |
| II. Security Before Convenience | Authentication, authorization, Argon2id, secure cookies, MFA, no plaintext secrets, threat model | Every endpoint except the documented authentication entry points and public health/liveness endpoints requires authentication and backend authorization. The public authentication surface is limited to the endpoints enumerated in `contracts/openapi.yaml`. Passwords use Argon2id. Sessions are opaque, server-side, rotated and revocable with the mandated cookie attributes in production, with an explicitly enabled loopback-only development exception; production TLS terminates at the edge with HSTS. Privileged MFA is required by default. Secrets live behind `SecretsProvider`. A threat model is authored in `docs/security/threat-model-auth.md` before implementation. |
| III. Human-Controlled Change & Opt-In Solo Mode | Read-only MVP; single-operator mode off by default; audit | This feature performs no managed-infrastructure change. `single_operator_mode` is created `FALSE`, requires explicit confirmation to enable, shows a warning, emits a `POLICY_CHANGED` audit event with severity `HIGH` on enable or disable, and has no operational effect until a later phase. |
| IV. Least Privilege & Blast-Radius Containment | No arbitrary remote execution; scoped roles; secrets not readable | No SSH or remote executor is introduced. Roles are enforced at the application boundary. Passwords, TOTP seeds and session tokens are never returned after issuance. Stable UUIDv7 user identities are used. |
| V. Immutable & Redacted Audit Trail | Append-only audit; correlation; redaction | `audit_events` is append-only with a PostgreSQL trigger rejecting update and ordinary delete; only the separate retention role may purge expired rows, and that role is not granted to the application. Every installation, authentication, denial, lifecycle, MFA and policy event is recorded with a correlation ID and redacted details. A centralized `SecretRedactor` is mandatory. |
| VI. Modular Monolith & Adapter Boundaries | `domain`, `application`, `adapters`, `web/api`; no microservices | A single Maven module uses package layers `domain`, `application`, `adapters`, `web` and `cli`, enforced by ArchUnit. `SecretsProvider` isolates OpenBao/local encryption. There are no microservices. |
| VII. Kubernetes-Native & Reproducible Deployment | Compose and Kubernetes; non-root; probes; resource limits | The plan delivers Compose assets for single-VPS/dogfooding and a Helm chart for production. A separate, explicitly non-production evaluation umbrella chart may bundle throwaway PostgreSQL and ephemeral OpenBao for a first look. The production Compose profile and the production Helm chart both use non-root security contexts, read-only root filesystems, resource requests/limits, liveness/readiness probes, and edge TLS/HSTS. |
| VIII. Specification-Driven & Test-Verified Delivery | Spec, tests, negative cases, docs | This plan follows the approved spec. Every user story has positive and negative tests, including 401/403 and domain-rejection cases with audit assertions. Operational docs and the threat model are updated in the same change. |

**Gate result**: PASS. No violations require a Complexity Tracking entry. The only added infrastructure is a secrets provider and PostgreSQL, both required by the Constitution and the feature specification.

## Project Structure

### Documentation (this feature)

```text
specs/001-install-auth-foundation/
├── plan.md              # This file
├── research.md          # Phase 0 decisions and alternatives
├── data-model.md        # Feature-specific persistence and state contracts
├── quickstart.md        # End-to-end validation guide
├── contracts/
│   ├── openapi.yaml     # Public HTTP contract
│   └── cli.md           # Installer and recovery command contract
├── checklists/
│   └── requirements.md  # Specification quality checklist
└── tasks.md             # Phase 2 output (/speckit.tasks command - not created here)
```

### Source Code (repository root)

```text
backend/
├── pom.xml
├── src/main/java/io/k9ops/
│   ├── K9OpsApplication.java
│   ├── cli/
│   │   ├── K9OpsCli.java
│   │   ├── InstallCommand.java
│   │   ├── StatusCommand.java
│   │   └── AdminRecoveryCommand.java
│   ├── domain/
│   │   ├── identity/
│   │   │   ├── User.java
│   │   │   ├── UserId.java
│   │   │   ├── EmailAddress.java
│   │   │   ├── UserRole.java
│   │   │   ├── UserStatus.java
│   │   │   ├── SessionState.java
│   │   │   └── PasswordPolicy.java
│   │   ├── policy/
│   │   │   └── SystemPolicy.java
│   │   ├── audit/
│   │   │   ├── AuditEvent.java
│   │   │   └── AuditAction.java
│   │   └── herd/
│   │       └── Herd.java
│   ├── application/
│   │   ├── auth/
│   │   │   ├── AuthenticationService.java
│   │   │   ├── SessionService.java
│   │   │   ├── MfaService.java
│   │   │   ├── LoginThrottleService.java
│   │   │   ├── PasswordService.java
│   │   │   └── SessionHousekeeping.java
│   │   ├── user/
│   │   │   └── UserAdminService.java
│   │   ├── policy/
│   │   │   └── SystemPolicyService.java
│   │   ├── audit/
│   │   │   ├── AuditService.java
│   │   │   └── SecretRedactor.java
│   │   ├── install/
│   │   │   └── InstallationService.java
│   │   └── port/
│   │       ├── UserRepository.java
│   │       ├── SessionRepository.java
│   │       ├── LoginAttemptRepository.java
│   │       ├── PolicyRepository.java
│   │       ├── AuditRepository.java
│   │       ├── HerdRepository.java
│   │       ├── SecretsProvider.java
│   │       ├── PasswordHasher.java
│   │       ├── TotpVerifier.java
│   │       └── ClockProvider.java
│   ├── adapters/
│   │   ├── persistence/
│   │   │   ├── jdbc/
│   │   │   └── rowmapper/
│   │   ├── secrets/
│   │   │   ├── openbao/OpenBaoSecretsProvider.java
│   │   │   └── local/LocalEncryptedSecretsProvider.java
│   │   ├── logging/
│   │   │   └── RedactingMessageConverter.java
│   │   └── security/
│   │       ├── Argon2PasswordHasher.java
│   │       ├── TotpService.java
│   │       ├── SessionAuthenticationFilter.java
│   │       ├── CurrentActor.java
│   │       └── CsrfSupport.java
│   ├── web/
│   │   ├── api/
│   │   │   ├── AuthController.java
│   │   │   ├── UserAdminController.java
│   │   │   ├── SettingsController.java
│   │   │   └── AuditController.java
│   │   ├── dto/
│   │   └── error/
│   └── config/
│       ├── SecurityConfig.java
│       ├── FlywayConfig.java
│       ├── JacksonConfig.java
│       └── ObservabilityConfig.java
├── src/main/resources/
│   ├── application.yml
│   ├── application-dev.yml
│   ├── application-cli.yml
│   ├── logback-spring.xml
│   └── db/migration/
│       ├── V1__users_and_policy.sql
│       ├── V2__herds_and_audit.sql
│       ├── V3__sessions_and_throttle.sql
│       └── V4__audit_append_only_trigger.sql
└── src/test/java/io/k9ops/
    ├── architecture/ArchitectureTest.java
    ├── unit/
    ├── integration/
    └── security/

frontend/
├── package.json
├── vite.config.ts
├── src/
│   ├── main.ts
│   ├── App.vue
│   ├── router/
│   ├── stores/
│   ├── api/
│   ├── components/
│   └── views/
│       ├── LoginView.vue
│       ├── MfaChallengeView.vue
│       ├── MfaEnrollmentView.vue
│       ├── ChangePasswordView.vue
│       ├── ProfileView.vue
│       ├── UsersView.vue
│       ├── UserFormView.vue
│       ├── SettingsView.vue
│       └── AuditView.vue
└── tests/
    ├── unit/
    └── e2e/

deploy/
├── helm/k9ops-eval/      # evaluation-only umbrella chart (non-production)
├── compose/
│   ├── compose.yaml
│   ├── compose.dev.yaml
│   ├── compose.openbao.yaml
│   └── .env.example
├── helm/k9ops/
│   ├── Chart.yaml
│   ├── values.yaml
│   └── templates/
└── kubernetes/installer-pod.yaml

docs/
├── security/threat-model-auth.md
└── operations/
    ├── install.md
    └── recovery.md
```

**Structure Decision**: One Maven module for the backend keeps operational simplicity while package boundaries plus ArchUnit enforce the modular-monolith rules. The CLI shares the application and adapter layers rather than calling an unauthenticated HTTP setup endpoint. The front end is a separate Vite project. Deployment assets are separated by target and use the same application image, which contains both the web entry point and the CLI entry point.

## Phase 0: Research

Research decisions are captured in [research.md](research.md). Key resolutions:

- Interactive CLI installer rather than a browser setup endpoint.
- Opaque server-side session tokens, hashed at rest, with a custom `user_sessions` table.
- Argon2id with OWASP-aligned parameters and a constant-time dummy verification for unknown accounts.
- TOTP MFA with secrets held only by the configured `SecretsProvider`.
- PostgreSQL-backed login throttling keyed by both subject hash and source hash.
- Spring Security CSRF cookie/header protection.
- Append-only audit enforced by a database trigger and a centralized redactor.
- OpenAPI 3.1 as the authoritative HTTP contract.
- Compose and Helm as the two required deployment paths.

No `NEEDS CLARIFICATION` items remain.

## Phase 1: Design

Design outputs:

- [data-model.md](data-model.md): feature schema additions, constraints, indexes and state transitions.
- [contracts/openapi.yaml](contracts/openapi.yaml): HTTP API contract.
- [contracts/cli.md](contracts/cli.md): installer and recovery command contract.
- [quickstart.md](quickstart.md): end-to-end validation guide.
- [docs/security/threat-model-auth.md](../../docs/security/threat-model-auth.md): authentication and secrets threat model required by Constitution Principle II.

### Data model deltas

The feature implements the baseline tables it needs (`users`, `system_settings`, `audit_events`, `service_principals`, `herds`, `herd_environments`) and adds:

- `user_sessions` for revocable server-side sessions.
- `login_attempts` for subject/source throttling.
- `users.must_change_password`, `users.password_changed_at`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`.
- `system_settings.version` and `system_settings.installation_completed_at`.
- The audit action vocabulary needed for installation, user lifecycle, session revocation and MFA events, plus an audit severity field used for high-severity single-operator events.

All additions are forward-only migrations and preserve the baseline contracts in `docs/DATA-MODEL.md`.

### Interface contracts

- HTTP API under `/api/v1` with RFC 9457 problem details, session-cookie authentication, CSRF header protection, RFC 3339 timestamps, UUIDv7 identifiers and cursor-free page/size pagination.
- CLI contract for `k9ops install`, `k9ops admin reset-mfa`, `k9ops admin reset-password` and `k9ops admin unlock`, with deterministic exit codes and non-echoing password prompts.
- Health contract: public liveness and readiness endpoints with no sensitive details.

### Security design

- Passwords: Argon2id, 32-byte hash, 16-byte salt, 19 MiB memory, 2 iterations, 1 lane; verified through a constant-time dummy hash for unknown accounts.
- Sessions: 256-bit random token in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie in production, with an explicitly enabled loopback-bound development exception; SHA-256 token hash in PostgreSQL; 30-minute idle and 12-hour absolute expiry; rotation on every state transition; revocation on logout, password change/reset, deactivation, MFA reset and break-glass.
- Session states: `PASSWORD_CHANGE_REQUIRED`, `MFA_ENROLLMENT_REQUIRED`, `MFA_CHALLENGE_REQUIRED`, `ACTIVE`; restricted states can reach only the corresponding next step and logout.
- MFA: RFC 6238 TOTP, 30-second step, 6 digits, ±1 step skew; secret generated at enrolment, stored only by `SecretsProvider`, activated only after a valid code.
- Authorization: `ADMIN` only for user administration, settings and audit; `OPERATOR`/`VIEWER` denied with audited `AUTHZ_DENIED`; last-active-admin protection serialized with row locks.
- Policy visibility: the full settings document is `ADMIN`-only; the `singleOperatorModeEnabled` warning is the only policy-derived value exposed to all authenticated users, to satisfy the persistent warning requirement.
- Audit: append-only trigger, correlation IDs, system/unauthenticated actor rules, severity for high-severity single-operator events, centralized redaction, no audit mutation endpoints.
- Deployment: production Compose and Helm use non-root, read-only root filesystems, dropped capabilities, explicit resource limits and probes; production TLS terminates at the reverse proxy/Ingress with HSTS; no default secrets in images or manifests.

### Validation strategy

- Unit tests for password policy, TOTP, session expiry, redaction and state transitions.
- Testcontainers integration tests for migrations, installer atomicity, unique constraints, last-admin protection, audit triggers, session revocation, session housekeeping, HTTPS/Secure-cookie behavior, upgrade preservation and RBAC.
- ArchUnit tests for layer boundaries and forbidden dependencies.
- OpenAPI contract tests and Playwright end-to-end tests for the critical journeys.
- Negative tests for invalid credentials, expired/revoked sessions, CSRF failures, duplicate emails, self-privilege changes, last-admin demotion, unauthorized admin calls and secret leakage.
- CI gates: compile, format/lint, ArchUnit, unit/integration tests, Gitleaks, Trivy, SBOM and image signing on release.

## Post-Design Constitution Re-check

The design remains compliant with all eight principles. No new trust boundary beyond authentication, secrets and the installer is introduced, and each is covered by the threat model and the security tests. No Complexity Tracking exceptions are required.

## Complexity Tracking

No Constitution Check violations or unjustified complexity.
