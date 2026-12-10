# Phase 0 Research: Install, Bootstrap and User Authentication

**Feature**: [spec.md](spec.md)
**Plan**: [plan.md](plan.md)
**Date**: 2026-12-10

This document records the decisions that resolve the technical unknowns in the plan. No `NEEDS CLARIFICATION` items remain in the specification or the plan.

## 1. First-administrator creation

**Decision**: Provide an interactive CLI installer that uses the same application services, database and secrets adapter as the web application. It runs as a one-off process or deployment job with deployment-level access, prompts for the administrator's email, display name and password, and creates the administrator, singleton policy, `k9ops-self` Herd and initial production Environment in one transaction. It exposes no HTTP setup endpoint and accepts no password on the command line.

**Rationale**: The operator confirmed an interactive CLI installer. It avoids a first-visitor takeover, works for both Compose and Kubernetes, keeps the password out of browser traffic and logs, and allows the installer to run before the web application accepts authenticated traffic. Using the application services avoids duplicating validation and keeps the installation auditable.

**Alternatives considered**:

- Browser-based setup wizard guarded by a one-time token. Rejected because the operator preferred a CLI and because a network-exposed setup surface adds a trust boundary.
- Administrator credentials supplied through environment variables or a secret file. Rejected because the feature requires interactive prompting and because environment variables leak into process listings and container metadata.
- Helm hook or Compose entrypoint that runs automatically. Rejected because interactive prompts do not fit an unattended hook and automatic initialization can race or run with unintended credentials.
- Creating the first administrator through an unauthenticated HTTP endpoint. Rejected as insecure.

## 2. Session management

**Decision**: Use opaque random session tokens in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie. Store only a SHA-256 hash of the token in a new `user_sessions` table. The session record carries the user, a session state, idle and absolute expiry, revocation metadata and request metadata. Validate the session on every request by joining to the user row so role and active-status changes apply immediately.

**Rationale**: Server-side sessions support immediate revocation, which the specification requires for logout, deactivation, password reset, MFA reset and break-glass recovery. Hashing the token at rest means a database read does not yield a usable session. A custom table gives explicit control over the state machine for forced password change and MFA.

**Cookie transport decision**: Production sessions use `Secure` cookies over HTTPS, with TLS terminated at the reverse proxy or Ingress and HSTS enabled. The only exception is an explicitly enabled loopback development profile: it may set `Secure=false` only when the application is bound to `127.0.0.1`; the application must refuse to start otherwise. This keeps local Compose usable without weakening the production default.

**Alternatives considered**:

- JWT access tokens. Rejected because stateless tokens cannot be revoked immediately without a denylist, which recreates server-side state.
- Spring Session JDBC. Rejected because its serialized session attributes obscure the security state and make the state machine harder to test and audit.
- Signed cookies. Rejected because revocation and server-side expiry become cumbersome.
- In-memory sessions. Rejected because restart and multi-process deployment would lose sessions and the feature requires durable revocation.

## 3. Password hashing and verification

**Decision**: Use Argon2id with OWASP-aligned parameters: 19 MiB memory, 2 iterations, 1 lane, 16-byte salt and 32-byte hash. Use Spring Security's Argon2 encoder backed by Bouncy Castle. For an unknown account, verify against a fixed dummy hash so the response time does not disclose whether the email exists. Enforce 12–128 Unicode characters and reject whitespace-only passwords.

**Rationale**: The Constitution mandates Argon2id. The parameters follow current OWASP guidance and are expensive enough to slow offline guessing without making interactive login impractical on a small VPS. The dummy verification reduces account-enumeration signal.

**Alternatives considered**:

- BCrypt or PBKDF2. Rejected because the Constitution mandates Argon2id.
- Stronger Argon2 parameters. Rejected for the initial release because they would raise login latency and memory pressure on a single-VPS deployment; the parameters are configurable for future tuning.
- Checking a breached-password service. Rejected because it would require an external dependency and send password material outside the installation.

## 4. Multi-factor authentication

**Decision**: Use TOTP (RFC 6238), 30-second step, 6 digits, SHA-1, with a ±1 step clock-skew window. Generate a 160-bit secret at enrolment. Store the secret only through the `SecretsProvider`; keep only the opaque reference and an `mfa_enabled` flag in PostgreSQL. Require a valid code to activate enrolment. Require MFA for `ADMIN` and `OPERATOR` when `mfa_required_for_privileged_roles` is true, which is the default.

**Rationale**: TOTP is widely supported by authenticator applications, self-hosted-friendly and does not require email or SMS. The secret-reference model satisfies the Constitution's prohibition on plaintext secrets in PostgreSQL. The default policy satisfies the Constitution's privilege requirement.

**Alternatives considered**:

- WebAuthn/passkeys. Deferred; it is stronger against phishing but adds browser and recovery complexity beyond this foundation.
- Email or SMS one-time codes. Rejected because email delivery is out of scope and SMS is insecure and requires an external provider.
- Recovery codes stored in the database. Deferred because it requires another secret store and recovery contract; the host-level break-glass CLI covers the immediate lockout risk.

## 5. Secrets provider

**Decision**: Define a `SecretsProvider` port with two adapters:

- `OpenBaoSecretsProvider` for production, using the OpenBao KV v2 HTTP API and a deployment-scoped token.
- `LocalEncryptedSecretsProvider` for development and CI, using AES-256-GCM with a key supplied through a protected file or environment variable; it never writes plaintext.

**Rationale**: The Constitution requires external secrets integration or SOPS+age and forbids treating Kubernetes Secrets alone as sufficient. OpenBao is the reference adapter. The local adapter keeps developer and CI setup lightweight without weakening the production path.

**Alternatives considered**:

- PostgreSQL column encryption. Rejected because the database would hold both ciphertext and key material or require an external key anyway.
- Kubernetes Secrets only. Rejected by the Constitution.
- SOPS+age at runtime. Rejected because SOPS is intended for repository-tracked deployment secrets, not application-managed TOTP seeds.
- HashiCorp Vault SDK. Not required; OpenBao exposes a compatible HTTP API, so a small adapter avoids a vendor SDK dependency.

## 6. Login throttling and account enumeration

**Decision**: Persist login attempts in a `login_attempts` table keyed by a SHA-256 hash of the normalized email and a SHA-256 hash of the client source address. Lock for fifteen minutes after five failures in a fifteen-minute window for either the subject or the source. Apply the same generic response for unknown accounts and wrong passwords. Run the dummy password verification for unknown accounts. Trust forwarded client addresses only from explicitly configured proxies.

**Rationale**: Database-backed counters survive restarts and work across processes. Checking both subject and source prevents an attacker from probing many accounts from one source and prevents a distributed attack from locking a known account indefinitely. Hashing the identifiers reduces the sensitivity of the throttle table.

**Alternatives considered**:

- In-memory counters. Rejected because a restart or a second process resets them.
- Redis. Rejected as an unnecessary additional service for the MVP.
- Account-only lockout. Rejected because it leaks account existence and enables targeted denial of service.
- External rate-limiting proxy. Not required for the self-hosted MVP and would not protect the application if the proxy were bypassed.

## 7. CSRF and browser security

**Decision**: Use Spring Security's CSRF protection with a `CookieCsrfTokenRepository` and an `X-XSRF-TOKEN` header for all mutating requests. The CSRF cookie is deliberately readable by the SPA but is not a secret. Use `SameSite=Strict` on the session cookie, a strict Content Security Policy, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, and `Cache-Control: no-store` on authenticated responses.

**Rationale**: `SameSite=Strict` is a strong first line but is not sufficient on its own. The double-submit CSRF token is the standard Spring Security pattern for a cookie-authenticated SPA and is straightforward to test.

**Alternatives considered**:

- Relying only on `SameSite=Strict`. Rejected because older browsers and some flows can behave differently, and the specification requires explicit CSRF protection.
- A custom CSRF token scheme. Rejected as unnecessary reinvention.
- Authorization headers instead of cookies. Rejected because the Constitution specifies session cookies.

## 8. Audit trail

**Decision**: Keep the baseline `audit_events` table, add the action values required by this feature, and enforce append-only behavior with a PostgreSQL trigger that rejects `UPDATE` and ordinary `DELETE`. Write audit records from application services through a single `AuditService` that assigns a correlation ID and passes `details_json` through `SecretRedactor`. Expose a read-only, paginated audit query to `ADMIN`. Do not expose mutation endpoints.

**Rationale**: The Constitution requires an immutable, redacted audit trail. The database trigger is the strongest available guard inside the application boundary. A single writer service prevents inconsistent event shapes. A read-only query makes the trail useful without weakening it.

**Alternatives considered**:

- Log-only audit. Rejected because logs are not queryable or immutable in the required sense.
- A separate audit service. Rejected as unnecessary microservice complexity.
- Application-level immutability only. Rejected because a bug or a direct SQL path could still mutate records; the trigger provides a second layer.

## 9. API error contract

**Decision**: Use RFC 9457 `application/problem+json` for errors with stable machine-readable `code` values and a `correlationId`. Authentication failures use the same generic `AUTH_INVALID_CREDENTIALS` response for unknown accounts and wrong passwords. Authorization failures use `AUTH_FORBIDDEN`. Domain conflicts use `409` with specific codes such as `USER_LAST_ADMIN` and `USER_VERSION_CONFLICT`.

**Rationale**: A standard error shape simplifies the SPA and contract tests. Stable codes let the UI distinguish recoverable states such as forced password change or MFA enrollment without parsing prose. Generic authentication errors prevent enumeration.

**Alternatives considered**:

- A custom response envelope. Rejected because RFC 9457 is standard and sufficient.
- Exposing stack traces or exception class names. Rejected by the Constitution and the specification.

## 10. Session state machine

**Decision**: Model the post-password session as one of `PASSWORD_CHANGE_REQUIRED`, `MFA_ENROLLMENT_REQUIRED`, `MFA_CHALLENGE_REQUIRED` or `ACTIVE`. Restricted sessions may reach only the next required step, logout and the CSRF endpoint. Rotate the session token on every state transition. Transition in this order:

1. Password accepted.
2. If `must_change_password`, enter `PASSWORD_CHANGE_REQUIRED`.
3. After the password change, if privileged MFA is required and the user is not enrolled, enter `MFA_ENROLLMENT_REQUIRED`.
4. Otherwise, if the user has MFA enabled, enter `MFA_CHALLENGE_REQUIRED`.
5. On successful MFA verification or enrollment, enter `ACTIVE`.

**Rationale**: A single session record with an explicit state makes forced password change and MFA enforceable without creating a second token type. Rotation on transition prevents session fixation and makes privilege elevation explicit.

**Alternatives considered**:

- Separate short-lived challenge tokens. Viable, but it adds a second credential format and more storage. The session-state approach is simpler and still revocable.
- Allowing partial access with a warning. Rejected because the specification requires the required step before protected functions.

## 11. Authorization model

**Decision**: Enforce authorization in application services with `@PreAuthorize` plus explicit domain checks. Load the current user and role from PostgreSQL on every authenticated request. Protect the last active administrator with a transaction that locks all active administrator rows before a role change or deactivation. Reject self-role changes and self-reactivation.

**Rationale**: Service-level enforcement satisfies the Constitution's requirement that authorization be enforced at the application/service boundary. Loading the current row on each request makes role and active-status changes effective on the next request. Row locking prevents two concurrent demotions from leaving zero administrators.

**Alternatives considered**:

- UI-only hiding. Rejected. It is not authorization.
- Controller-only checks. Rejected because direct service calls or future adapters could bypass them.
- A cached authorization snapshot. Rejected because it would delay role changes and violate the next-request requirement.
- A database trigger for last-admin protection. Considered, but a service-level transactional check with row locks is easier to test and gives a clear domain error.

## 12. HTTP contract and client generation

**Decision**: Maintain `contracts/openapi.yaml` as the authoritative OpenAPI 3.1 contract. Generate TypeScript request/response types for the SPA with `openapi-typescript` in CI. Add a contract test that compares the running application's generated OpenAPI document with the checked-in contract.

**Rationale**: A contract-first artifact keeps the SPA and backend aligned and gives reviewers a single place to inspect the interface. Generated types reduce drift. A comparison test catches accidental divergence.

**Alternatives considered**:

- Code-first springdoc only. Rejected because the contract would be a byproduct rather than a reviewed design artifact.
- Hand-written TypeScript types. Rejected because drift is likely.
- Full server-code generation. Rejected as heavier than needed for a small API; controller tests and the contract comparison provide the same protection with less ceremony.

## 13. Front-end architecture

**Decision**: Vue 3 with TypeScript, Vite, Pinia and Vue Router. Build small accessible local components rather than adopting a heavy UI framework. Use Vitest and Vue Test Utils for component logic and Playwright for the end-to-end journeys.

**Rationale**: Vue and TypeScript are the Constitution's reference stack. A small component layer keeps the bundle and dependency surface controlled for an authentication-focused feature. Playwright covers the flows that unit tests cannot: cookie handling, redirects and MFA prompts.

**Alternatives considered**:

- A large component framework. Not rejected on principle, but deferred to avoid unnecessary dependency and bundle weight in the first feature.
- Server-rendered pages. Rejected because the project already selects a Vue SPA.
- React. Rejected because the Constitution names Vue.

## 14. Deployment packaging

**Decision**: Provide both required paths:

- Docker Compose for local development and a single VPS. The development overlay uses the local encrypted secrets adapter. The production-oriented Compose file uses PostgreSQL and OpenBao with persistent storage and documented initialization/unseal steps, and terminates TLS at a reverse proxy or documented external edge.
- A Helm chart for Kubernetes with an application Deployment, Service, optional TLS Ingress with HSTS, ConfigMap, external PostgreSQL and OpenBao references, and a manual installer Pod template.
- A separate `k9ops-eval` umbrella chart for evaluation only, depending on the production chart, a throwaway PostgreSQL subchart and OpenBao in dev mode. It is never the production path, is documented as ephemeral, and does not change the installer's behaviour.

Both paths use the same application image. The image contains the web entry point and the CLI entry point. Migrations run at application startup and in the installer under Flyway's migration lock.

**Rationale**: The Constitution requires Kubernetes-native deployment and a lightweight Compose option. Reusing one image reduces drift. Keeping PostgreSQL and OpenBao external to the chart matches the operator-sovereignty and backup expectations.

**Alternatives considered**:

- Compose only. Rejected because it does not satisfy the Constitution.
- Helm only. Rejected because it fails the single-VPS and local-development requirement.
- Bundling PostgreSQL and OpenBao inside the production application chart. Rejected because it couples the platform to a particular database or secrets deployment and complicates upgrades. A separate, explicitly non-production evaluation umbrella chart is acceptable because it does not change the production contract and is clearly labelled as throwaway.
- Running the installer automatically in a Helm hook. Rejected because it must be interactive.

## 15. Logging, correlation and observability

**Decision**: Emit structured JSON logs with a correlation ID, request path, status, duration and actor ID when available. Accept an inbound `X-Correlation-ID` only from trusted proxies; otherwise generate one. Never log request bodies for authentication, user creation or password reset. Expose Micrometer metrics and public liveness/readiness endpoints. Readiness checks PostgreSQL, Flyway completion and the configured secrets provider; liveness checks only the process.

**Rationale**: Correlation IDs are required by the audit contract. Structured logs support later observability without introducing a backend dependency. Readiness including the secrets provider avoids serving MFA-dependent logins when the provider is unavailable.

**Alternatives considered**:

- Logging full requests for debugging. Rejected because it risks secret leakage.
- A mandatory OpenSearch/Prometheus dependency. Rejected; observability backends remain optional per the Constitution.

## 16. Testing and CI

**Decision**: Use JUnit 5, AssertJ and Testcontainers PostgreSQL for backend tests; ArchUnit for layer rules; MockMvc/WebTestClient for HTTP contract and security tests; Vitest for the SPA; Playwright for end-to-end flows. CI runs compile, formatting, ArchUnit, unit and integration tests, Gitleaks, Trivy, SBOM generation and image signing on release.

**Rationale**: This matches the Constitution's testing and supply-chain gates and covers persistence, authorization and audit flows with real PostgreSQL behavior. Playwright covers the browser cookie and redirect behavior that unit tests cannot.

**Alternatives considered**:

- H2 or an in-memory database. Rejected because PostgreSQL-specific constraints, triggers and locking are central to this feature.
- Mocks for persistence. Rejected for integration and security flows; they cannot verify triggers, constraints or transaction isolation.
- Manual end-to-end testing only. Rejected as non-deterministic and non-repeatable.

## 17. Data-model gaps resolved by this feature

The baseline data model intentionally leaves feature-specific persistence to the opening specification. This feature adds:

- `user_sessions` and `login_attempts`.
- `users.must_change_password`, `users.password_changed_at` and `users.mfa_enrolled_at`.
- `system_settings.version` and `system_settings.installation_completed_at`.
- The audit action vocabulary for installation, user lifecycle, session revocation and MFA events.

These additions are documented in [data-model.md](data-model.md) and implemented through forward-only Flyway migrations. They do not alter the baseline meaning of existing columns.

## 18. Open questions

None. All specification ambiguities are resolved, and the technical choices above are sufficient to produce the task breakdown.
