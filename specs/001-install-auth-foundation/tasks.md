# Tasks: Install, Bootstrap and User Authentication

**Input**: Design documents from `/specs/001-install-auth-foundation/`
**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: Included because the feature specification, Constitution, and plan require deterministic unit, integration, contract, negative-security, and end-to-end tests.

**Organization**: Tasks are grouped by user story so each story can be implemented, tested, and demonstrated independently.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependency on an incomplete task).
- **[Story]**: User story label (`US1`–`US7`) for story-phase tasks only.
- Every task includes an exact repository path.

## Path Conventions

- **Backend**: `backend/src/main/java/io/k9ops/`
- **Backend tests**: `backend/src/test/java/io/k9ops/`
- **Migrations**: `backend/src/main/resources/db/migration/`
- **Front end**: `frontend/src/`
- **Front-end tests**: `frontend/tests/`
- **Deployment**: `deploy/`
- **Documentation**: `docs/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project initialization and the build/deployment skeleton.

- [X] T001 Create the Maven backend project, Spring Boot main class, and base dependencies in `backend/pom.xml` and `backend/src/main/java/io/k9ops/K9OpsApplication.java`.
- [X] T002 [P] Configure backend formatting and static analysis in `backend/config/checkstyle.xml` and the Maven plugin section of `backend/pom.xml`.
- [X] T003 [P] Create the Vue 3 + TypeScript + Vite front end with Pinia, Vue Router, Vitest, Playwright and lint/format configuration in `frontend/package.json`, `frontend/vite.config.ts`, `frontend/tsconfig.json`, `frontend/eslint.config.js`, `frontend/playwright.config.ts`.
- [X] T004 [P] Create the Compose deployment skeleton, environment template, and local secret-key instructions in `deploy/compose/compose.yaml`, `deploy/compose/compose.dev.yaml`, `deploy/compose/.env.example`.
- [X] T005 [P] Create the Helm chart skeleton with deployment, service, configmap, probes, resource limits and security context in `deploy/helm/k9ops/Chart.yaml`, `deploy/helm/k9ops/values.yaml`, `deploy/helm/k9ops/templates/`.
- [X] T006 [P] Create the one-off interactive Kubernetes installer Pod manifest with `stdin`, `tty` and `envFrom` in `deploy/kubernetes/installer-pod.yaml`.
- [X] T007 [P] Create the operations documentation skeletons in `docs/operations/install.md` and `docs/operations/recovery.md`.
- [X] T008 [P] Configure the CI workflow and repository ignores in `.github/workflows/ci.yml` and `.gitignore`.
- [X] T009 [P] Add web, development and CLI application profiles in `backend/src/main/resources/application.yml`, `backend/src/main/resources/application-dev.yml`, `backend/src/main/resources/application-cli.yml`, with production `Secure` cookies, `server.address=0.0.0.0`, and a loopback-only development profile (`server.address=127.0.0.1`, `k9ops.security.cookie-secure=false`, `k9ops.security.allow-insecure-cookies=true`); create `backend/src/main/java/io/k9ops/config/FlywayConfig.java` and `JacksonConfig.java`.

**Checkpoint**: Build, front-end, deployment and configuration skeletons exist.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Shared schema, domain, persistence, security and test infrastructure required by every user story.

**⚠️ CRITICAL**: No user story work should begin until this phase is complete.

- [X] T010 Create `backend/src/main/resources/db/migration/V1__users_and_policy.sql` implementing `users` and `system_settings` with every constraint, index and enum in `data-model.md` (`users.id`, `users.email`, `users.display_name`, `users.password_hash`, `users.role`, `users.mfa_enabled`, `users.mfa_secret_ref`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`, `users.must_change_password`, `users.password_changed_at`, `users.active`, `users.created_at`, `users.updated_at`, `users.version`, `system_settings.id`, `system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`, `system_settings.audit_retention_days`, `system_settings.check_retention_days`, `system_settings.finding_stale_after_seconds`, `system_settings.finding_retention_days`, `system_settings.sbom_stale_after_seconds`, `system_settings.ephemeral_resource_retention_days`, `system_settings.push_reporting_interval_seconds`, `system_settings.execution_log_retention_days`, `system_settings.installation_completed_at`, `system_settings.updated_by_user_id`, `system_settings.updated_at`, `system_settings.version`).
- [X] T011 Create `backend/src/main/resources/db/migration/V2__herds_and_audit.sql` implementing `service_principals`, `herds`, `herd_environments` and `audit_events` with every constraint, index, actor rule and enum in `data-model.md` (`service_principals.id`, `service_principals.name`, `service_principals.kind`, `service_principals.scopes_json`, `service_principals.secret_ref`, `service_principals.active`, `service_principals.created_at`, `service_principals.updated_at`, `herds.id`, `herds.slug`, `herds.name`, `herds.description`, `herds.is_system_managed`, `herds.push_reporting_interval_seconds`, `herds.health_status`, `herds.health_reason`, `herds.created_at`, `herds.updated_at`, `herds.version`, `herd_environments.id`, `herd_environments.herd_id`, `herd_environments.slug`, `herd_environments.name`, `herd_environments.kind`, `herd_environments.ephemeral`, `herd_environments.reachability_mode`, `herd_environments.lifecycle_state`, `herd_environments.require_staging_validation`, `herd_environments.push_reporting_interval_seconds`, `herd_environments.health_status`, `herd_environments.health_reason`, `herd_environments.created_at`, `herd_environments.updated_at`, `herd_environments.version`, `audit_events.id`, `audit_events.occurred_at`, `audit_events.correlation_id`, `audit_events.actor_type`, `audit_events.actor_user_id`, `audit_events.actor_service_id`, `audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.target_id`, `audit_events.herd_id`, `audit_events.herd_environment_id`, `audit_events.maintenance_operation_id`, `audit_events.outcome`, `audit_events.single_operator_override`, `audit_events.details_json`).
- [X] T012 Create `backend/src/main/resources/db/migration/V3__sessions_and_throttle.sql` implementing `user_sessions` and `login_attempts` with every constraint, index, state and expiry rule in `data-model.md` (`user_sessions.id`, `user_sessions.user_id`, `user_sessions.token_hash`, `user_sessions.state`, `user_sessions.created_at`, `user_sessions.last_seen_at`, `user_sessions.idle_expires_at`, `user_sessions.absolute_expires_at`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`, `user_sessions.created_ip`, `user_sessions.user_agent`, `user_sessions.version`, `login_attempts.id`, `login_attempts.subject_hash`, `login_attempts.source_hash`, `login_attempts.occurred_at`, `login_attempts.successful`).
- [X] T013 Create `backend/src/main/resources/db/migration/V4__audit_append_only_trigger.sql` implementing the append-only trigger and retention-role exception per `data-model.md` (`audit_events.id`, `audit_events.action`, `audit_events.details_json`).
- [X] T014 [P] Create the identity domain models in `backend/src/main/java/io/k9ops/domain/identity/UserId.java`, `EmailAddress.java`, `UserRole.java`, `UserStatus.java`, `SessionState.java`, `PasswordPolicy.java`, `UserSession.java` per `data-model.md` (`users.id`, `users.email`, `users.role`, `users.active`, `users.password_hash`, `users.must_change_password`, `users.mfa_enabled`, `users.mfa_secret_ref`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`, `users.password_changed_at`, `users.version`, `user_sessions.state`).
- [X] T015 [P] Create the policy, audit and Herd domain models in `backend/src/main/java/io/k9ops/domain/policy/SystemPolicy.java`, `backend/src/main/java/io/k9ops/domain/audit/AuditAction.java`, `AuditEvent.java`, `backend/src/main/java/io/k9ops/domain/herd/Herd.java`, `HerdEnvironment.java` per `data-model.md` (`system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`, `system_settings.audit_retention_days`, `system_settings.check_retention_days`, `system_settings.finding_stale_after_seconds`, `system_settings.finding_retention_days`, `system_settings.sbom_stale_after_seconds`, `system_settings.ephemeral_resource_retention_days`, `system_settings.push_reporting_interval_seconds`, `system_settings.execution_log_retention_days`, `system_settings.installation_completed_at`, `system_settings.updated_by_user_id`, `system_settings.updated_at`, `system_settings.version`, `audit_events.correlation_id`, `audit_events.actor_type`, `audit_events.actor_user_id`, `audit_events.actor_service_id`, `audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.target_id`, `audit_events.herd_id`, `audit_events.herd_environment_id`, `audit_events.outcome`, `audit_events.single_operator_override`, `audit_events.details_json`, `herds.slug`, `herds.is_system_managed`, `herd_environments.herd_id`, `herd_environments.slug`, `herd_environments.kind`, `herd_environments.reachability_mode`, `herd_environments.lifecycle_state`, `herd_environments.ephemeral`).
- [X] T016 Create the application ports in `backend/src/main/java/io/k9ops/application/port/UserRepository.java`, `SessionRepository.java`, `LoginAttemptRepository.java`, `PolicyRepository.java`, `AuditRepository.java`, `HerdRepository.java`, `SecretsProvider.java`, `PasswordHasher.java`, `TotpVerifier.java`, `ClockProvider.java`.
- [X] T017 [P] Implement `backend/src/main/java/io/k9ops/adapters/persistence/jdbc/JdbcUserRepository.java` per `data-model.md` (`users.id`, `users.email`, `users.display_name`, `users.password_hash`, `users.role`, `users.mfa_enabled`, `users.mfa_secret_ref`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`, `users.must_change_password`, `users.password_changed_at`, `users.active`, `users.created_at`, `users.updated_at`, `users.version`).
- [X] T018 [P] Implement `backend/src/main/java/io/k9ops/adapters/persistence/jdbc/JdbcSessionRepository.java` per `data-model.md` (`user_sessions.id`, `user_sessions.user_id`, `user_sessions.token_hash`, `user_sessions.state`, `user_sessions.created_at`, `user_sessions.last_seen_at`, `user_sessions.idle_expires_at`, `user_sessions.absolute_expires_at`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`, `user_sessions.created_ip`, `user_sessions.user_agent`, `user_sessions.version`).
- [X] T019 [P] Implement `backend/src/main/java/io/k9ops/adapters/persistence/jdbc/JdbcLoginAttemptRepository.java` per `data-model.md` (`login_attempts.id`, `login_attempts.subject_hash`, `login_attempts.source_hash`, `login_attempts.occurred_at`, `login_attempts.successful`).
- [X] T020 [P] Implement `backend/src/main/java/io/k9ops/adapters/persistence/jdbc/JdbcPolicyRepository.java` per `data-model.md` (`system_settings.id`, `system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`, `system_settings.audit_retention_days`, `system_settings.check_retention_days`, `system_settings.finding_stale_after_seconds`, `system_settings.finding_retention_days`, `system_settings.sbom_stale_after_seconds`, `system_settings.ephemeral_resource_retention_days`, `system_settings.push_reporting_interval_seconds`, `system_settings.execution_log_retention_days`, `system_settings.installation_completed_at`, `system_settings.updated_by_user_id`, `system_settings.updated_at`, `system_settings.version`).
- [X] T021 [P] Implement `backend/src/main/java/io/k9ops/adapters/persistence/jdbc/JdbcAuditRepository.java` per `data-model.md` (`audit_events.id`, `audit_events.occurred_at`, `audit_events.correlation_id`, `audit_events.actor_type`, `audit_events.actor_user_id`, `audit_events.actor_service_id`, `audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.target_id`, `audit_events.herd_id`, `audit_events.herd_environment_id`, `audit_events.maintenance_operation_id`, `audit_events.outcome`, `audit_events.single_operator_override`, `audit_events.details_json`).
- [X] T022 [P] Implement `backend/src/main/java/io/k9ops/adapters/persistence/jdbc/JdbcHerdRepository.java` per `data-model.md` (`herds.id`, `herds.slug`, `herds.name`, `herds.description`, `herds.is_system_managed`, `herds.push_reporting_interval_seconds`, `herds.health_status`, `herds.health_reason`, `herds.created_at`, `herds.updated_at`, `herds.version`, `herd_environments.id`, `herd_environments.herd_id`, `herd_environments.slug`, `herd_environments.name`, `herd_environments.kind`, `herd_environments.ephemeral`, `herd_environments.reachability_mode`, `herd_environments.lifecycle_state`, `herd_environments.require_staging_validation`, `herd_environments.push_reporting_interval_seconds`, `herd_environments.health_status`, `herd_environments.health_reason`, `herd_environments.created_at`, `herd_environments.updated_at`, `herd_environments.version`).
- [X] T023 Implement `backend/src/main/java/io/k9ops/adapters/security/Argon2PasswordHasher.java` with OWASP-aligned parameters per `data-model.md` (`users.password_hash`).
- [X] T024 Implement `backend/src/main/java/io/k9ops/adapters/security/TotpService.java` for RFC 6238 with 30-second steps, 6 digits and ±1 step skew per `data-model.md` (`users.mfa_secret_ref`, `users.mfa_enabled`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`).
- [X] T025 [P] Implement `backend/src/main/java/io/k9ops/adapters/secrets/openbao/OpenBaoSecretsProvider.java` using the OpenBao KV v2 HTTP API per `data-model.md` (`users.mfa_secret_ref`).
- [X] T026 [P] Implement `backend/src/main/java/io/k9ops/adapters/secrets/local/LocalEncryptedSecretsProvider.java` using AES-256-GCM with a protected key file per `data-model.md` (`users.mfa_secret_ref`).
- [X] T027 Implement `backend/src/main/java/io/k9ops/application/audit/SecretRedactor.java` and wire it into the application logging pipeline through `backend/src/main/java/io/k9ops/adapters/logging/RedactingMessageConverter.java` and `backend/src/main/resources/logback-spring.xml`; audit payloads use the same redactor per `data-model.md` (`audit_events.details_json`).
- [X] T028 Implement `backend/src/main/java/io/k9ops/application/audit/AuditService.java` with append-only correlation and actor rules per `data-model.md` (`audit_events.occurred_at`, `audit_events.correlation_id`, `audit_events.actor_type`, `audit_events.actor_user_id`, `audit_events.actor_service_id`, `audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.target_id`, `audit_events.outcome`, `audit_events.single_operator_override`, `audit_events.details_json`).
- [X] T029 Implement `backend/src/main/java/io/k9ops/application/auth/SessionService.java` with token hashing, 30-minute idle expiry, 12-hour absolute expiry, 5-minute restricted-state expiry, rotation and revocation per `data-model.md` (`user_sessions.token_hash`, `user_sessions.state`, `user_sessions.created_at`, `user_sessions.last_seen_at`, `user_sessions.idle_expires_at`, `user_sessions.absolute_expires_at`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`).
- [X] T030 Implement `backend/src/main/java/io/k9ops/adapters/security/SessionAuthenticationFilter.java` and `CurrentActor.java` to resolve the session and reload the current user on every request per `data-model.md` (`user_sessions.state`, `users.active`, `users.role`).
- [X] T031 Implement the initial `backend/src/main/java/io/k9ops/config/SecurityConfig.java` skeleton with the session cookie, CSRF cookie/header, public health allowlist, security headers and no-store responses, and a startup guard that refuses insecure cookies unless `server.address` is loopback and the mode is explicitly enabled, per `data-model.md` (`users.role`, `user_sessions.state`); US2 T062 completes the full production cookie/HTTPS behavior.
- [X] T032 Implement `backend/src/main/java/io/k9ops/web/error/ApiExceptionHandler.java` with RFC 9457 Problem Details, stable codes and correlation IDs, plus readiness and liveness indicators in `backend/src/main/java/io/k9ops/config/ObservabilityConfig.java` per `data-model.md` (`audit_events.outcome`).
- [X] T033 Implement the minimal `backend/src/main/java/io/k9ops/application/auth/AuthenticationService.java` and `backend/src/main/java/io/k9ops/web/api/AuthController.java` contract for password verification, dummy-hash handling and session creation per `data-model.md` (`users.email`, `users.password_hash`, `users.active`, `users.must_change_password`, `users.role`, `user_sessions.state`); US2 T058/T063 complete lockout, state transitions, audit and all auth endpoints.
- [X] T034 [P] Implement the front-end API client, CSRF handling, error mapping, auth store and router shell in `frontend/src/api/client.ts`, `frontend/src/api/types.ts`, `frontend/src/stores/auth.ts`, `frontend/src/router/index.ts`; US2 T067 adds session-state routes and guards.
- [X] T035 Create ArchUnit boundary tests and the Testcontainers PostgreSQL test base in `backend/src/test/java/io/k9ops/architecture/ArchitectureTest.java`, `backend/src/test/java/io/k9ops/integration/TestcontainersConfiguration.java`, `backend/src/test/java/io/k9ops/integration/MigrationIT.java`, including an upgrade-preservation test that applies each migration step to V4 and asserts users, settings, `k9ops-self`, environments and audit history remain intact.
- [X] T036 Implement the CLI command dispatcher and no-web Spring profile in `backend/src/main/java/io/k9ops/cli/K9OpsCli.java` and `backend/src/main/resources/application-cli.yml`.
- [X] T037 Implement CLI configuration validation for database, secrets provider, trusted proxies and protected key files in `backend/src/main/java/io/k9ops/cli/CliConfiguration.java`.

**Checkpoint**: Schema, domain, persistence, security primitives, audit, health and test foundations are ready.

---

## Phase 3: User Story 1 - Install K9Ops and create the first administrator (Priority: P1) 🎯 MVP

**Goal**: A deployable instance whose CLI installer creates the first administrator, policy, `k9ops-self` Herd and production Environment atomically, with no default credential.

**Independent Test**: From an empty database, run `k9ops install`, verify the administrator, settings, Herd and audit record, confirm a second run is refused, and confirm the data survives restart.

### Tests for User Story 1

- [X] T038 [P] [US1] Unit-test installer validation, atomicity, advisory-lock and audit behavior in `backend/src/test/java/io/k9ops/unit/install/InstallationServiceTest.java` per `data-model.md` (`users.email`, `users.display_name`, `users.password_hash`, `system_settings.installation_completed_at`).
- [X] T039 [P] [US1] Integration-test installer success, refusal, persistence and concurrent runs in `backend/src/test/java/io/k9ops/integration/install/InstallerIT.java`.
- [X] T040 [P] [US1] Contract-test CLI prompts, non-TTY refusal, password-argument refusal and exit codes in `backend/src/test/java/io/k9ops/contract/InstallerCliTest.java`.
- [X] T041 [P] [US1] Integration-test public liveness/readiness and absence of sensitive details in `backend/src/test/java/io/k9ops/integration/HealthIT.java`.

### Implementation for User Story 1

- [X] T042 [US1] Implement `backend/src/main/java/io/k9ops/application/install/InstallationService.java` with the installation advisory lock, validation, administrator creation, policy defaults, `k9ops-self` Herd, production Environment and `INSTALL_COMPLETED` audit per `data-model.md` (`users.id`, `users.email`, `users.display_name`, `users.password_hash`, `users.role`, `users.active`, `users.must_change_password`, `users.password_changed_at`, `system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`, `system_settings.installation_completed_at`, `system_settings.updated_by_user_id`, `herds.slug`, `herds.is_system_managed`, `herd_environments.slug`, `herd_environments.kind`, `herd_environments.reachability_mode`, `audit_events.action`).
- [X] T043 [US1] Implement `backend/src/main/java/io/k9ops/cli/InstallCommand.java` with non-echoing prompts, TTY enforcement, no password arguments and deterministic exit codes per `data-model.md` (`users.email`, `users.display_name`, `users.password_hash`).
- [X] T044 [US1] Implement `backend/src/main/java/io/k9ops/cli/StatusCommand.java` as an optional operational helper to report installation state without personal data per `data-model.md` (`system_settings.installation_completed_at`); it is not part of the feature acceptance criteria.
- [X] T045 [US1] Wire the CLI commands, Spring CLI profile and exit-code mapping in `backend/src/main/java/io/k9ops/cli/K9OpsCli.java`, `backend/src/main/resources/application-cli.yml`.
- [X] T046 [US1] Implement the development Compose services for the application, PostgreSQL and the local encrypted secrets adapter, and define the shared production app hardening profile (non-root user, read-only root filesystem, tmpfs `/tmp`, `cap_drop: ALL`, `no-new-privileges`, CPU/memory limits and liveness healthcheck) in `deploy/compose/compose.yaml`, `deploy/compose/compose.dev.yaml`, `deploy/compose/.env.example`.
- [X] T047 [US1] Add the production Compose OpenBao service, persistent storage, documented initialization/unseal steps, production TLS termination/HSTS via a reverse proxy or documented external edge, and the production app hardening profile in `deploy/compose/compose.openbao.yaml`, `docs/operations/install.md` per `data-model.md` (`users.mfa_secret_ref`).
- [X] T048 [US1] Complete the Helm deployment, service, configmap, probes, non-root security context, resource limits, external PostgreSQL and OpenBao Secret references/values, and optional TLS Ingress with HSTS in `deploy/helm/k9ops/templates/` and `deploy/helm/k9ops/values.yaml` per the plan's deployment constraints.
- [X] T049 [US1] Complete the interactive Kubernetes installer Pod manifest with `envFrom` references to the application ConfigMap and the database and OpenBao Secrets (`k9ops-config`, `k9ops-db`, `k9ops-openbao`) in `deploy/kubernetes/installer-pod.yaml`.
- [X] T050 [US1] Write the Compose and Kubernetes installation runbook in `docs/operations/install.md`, including production TLS/certificate termination, HSTS, the loopback-only development cookie exception and `Secure`-cookie verification, per `data-model.md` (`users.email`, `system_settings.installation_completed_at`).
- [X] T051 [US1] Add `INSTALL_COMPLETED` and `INSTALL_REFUSED` audit paths and installation-state checks to `backend/src/main/java/io/k9ops/application/install/InstallationService.java` per `data-model.md` (`audit_events.action`, `audit_events.severity`, `audit_events.actor_type`, `audit_events.outcome`).

**Checkpoint**: A fresh instance can be installed, audited, restarted and re-checked; the installer refuses a second run.

---

## Phase 4: User Story 2 - Sign in securely, keep a session and sign out (Priority: P1)

**Goal**: Complete authentication, session lifecycle, lockout, expiry, rotation, CSRF and sign-out behavior.

**Independent Test**: Sign in with a known account, reach a protected page, sign out and confirm the session no longer works; wrong password and unknown email produce the same response and are audited.

### Tests for User Story 2

- [X] T052 [P] [US2] Unit-test password verification, generic failure, lockout and session-state selection in `backend/src/test/java/io/k9ops/unit/auth/AuthenticationServiceTest.java` per `data-model.md` (`users.password_hash`, `login_attempts.successful`, `user_sessions.state`).
- [X] T053 [P] [US2] Integration-test login success, wrong password, unknown email, lockout and audit events in `backend/src/test/java/io/k9ops/integration/auth/LoginIT.java`.
- [X] T054 [P] [US2] Integration-test session rotation, idle/absolute expiry, logout, deactivation, session housekeeping and replay refusal in `backend/src/test/java/io/k9ops/integration/auth/SessionIT.java`.
- [X] T055 [P] [US2] Integration-test CSRF rejection, cookie attributes, Secure-cookie/HTTPS behavior, the loopback-only insecure-cookie guard and security headers in `backend/src/test/java/io/k9ops/security/CsrfSecurityIT.java`.
- [X] T056 [P] [US2] Playwright-test sign-in, forced password change, sign-out and session rejection in `frontend/tests/e2e/auth.spec.ts`.

### Implementation for User Story 2

- [X] T057 [US2] Implement `backend/src/main/java/io/k9ops/application/auth/LoginThrottleService.java` with subject/source hashes, 5-failures/15-minutes and 15-minute refusal per `data-model.md` (`login_attempts.subject_hash`, `login_attempts.source_hash`, `login_attempts.occurred_at`, `login_attempts.successful`).
- [X] T058 [US2] Complete `backend/src/main/java/io/k9ops/application/auth/AuthenticationService.java` (extending T033) with the dummy hash, active-user check, must-change-password state, MFA state selection and audit events per `data-model.md` (`users.email`, `users.password_hash`, `users.active`, `users.must_change_password`, `users.role`, `user_sessions.state`).
- [X] T059 [US2] Implement `backend/src/main/java/io/k9ops/application/auth/PasswordService.java` for self-service password change with current-password re-authentication, `must_change_password` transition and other-session revocation per `data-model.md` (`users.password_hash`, `users.password_changed_at`, `users.must_change_password`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`).
- [X] T060 [US2] Extend `backend/src/main/java/io/k9ops/application/auth/SessionService.java` with idle/absolute expiry, token rotation, revocation and last-seen throttling, and implement the 30-day expired/revoked session housekeeping job in `backend/src/main/java/io/k9ops/application/auth/SessionHousekeeping.java` per `data-model.md` (`user_sessions.token_hash`, `user_sessions.state`, `user_sessions.idle_expires_at`, `user_sessions.absolute_expires_at`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`).
- [X] T061 [US2] Complete `backend/src/main/java/io/k9ops/adapters/security/SessionAuthenticationFilter.java` with restricted-state allowlists and current-user reload per `data-model.md` (`user_sessions.state`, `users.active`, `users.role`).
- [X] T062 [US2] Complete `backend/src/main/java/io/k9ops/config/SecurityConfig.java` (extending T031) with `HttpOnly`/`Secure`/`SameSite=Strict` cookies in production, the loopback-only insecure-cookie exception, CSRF, CSP, frame and MIME protections and no-store responses per `data-model.md` (`user_sessions.state`, `users.role`).
- [X] T063 [US2] Implement the login, logout, me, password and CSRF endpoints in `backend/src/main/java/io/k9ops/web/api/AuthController.java` per `data-model.md` (`users.email`, `user_sessions.state`).
- [X] T064 [US2] Implement `frontend/src/views/LoginView.vue` with generic failure and lockout handling.
- [X] T065 [US2] Implement `frontend/src/views/ChangePasswordView.vue` for forced and voluntary password changes per `data-model.md` (`users.must_change_password`).
- [X] T066 [US2] Implement the base `frontend/src/views/ProfileView.vue` showing the current user's email, display name and role per `data-model.md` (`users.email`, `users.display_name`, `users.role`, `users.mfa_enabled`).
- [X] T067 [US2] Add session-state routing and guards to `frontend/src/router/index.ts` and `frontend/src/stores/auth.ts` (extending T034) per `data-model.md` (`user_sessions.state`).
- [X] T068 [US2] Emit `AUTH_LOGIN`, `AUTH_FAILED`, `AUTHZ_DENIED` and `SESSION_REVOKED` audit events from the auth services per `data-model.md` (`audit_events.action`, `audit_events.severity`, `audit_events.actor_type`, `audit_events.outcome`).
- [X] T069 [US2] Implement `login_attempts` housekeeping older than 24 hours in `backend/src/main/java/io/k9ops/application/auth/LoginAttemptHousekeeping.java` per `data-model.md` (`login_attempts.occurred_at`).
- [X] T070 [US2] Ensure generic authentication errors, lockout responses and CSRF failures are non-enumerating and non-sensitive in `backend/src/main/java/io/k9ops/web/error/ApiExceptionHandler.java`.
- [X] T071 [US2] Add front-end unit tests for login, forced password change and session-state routing in `frontend/tests/unit/auth.spec.ts`.

**Checkpoint**: Sign-in, session security, lockout, expiry, CSRF, logout and deactivation behavior are complete.

---

## Phase 5: User Story 3 - Apply distinct permissions for ADMIN, OPERATOR and VIEWER (Priority: P1)

**Goal**: Backend-enforced roles, last-admin protection and role-aware navigation.

**Independent Test**: Seed one user per role, call admin and policy surfaces directly, and confirm `ADMIN` succeeds while `OPERATOR` and `VIEWER` receive `403` plus `AUTHZ_DENIED` audit records.

### Tests for User Story 3

- [X] T072 [P] [US3] Integration-test role authorization and audit denials for user and policy endpoints in `backend/src/test/java/io/k9ops/security/RbacIT.java`.
- [X] T073 [P] [US3] Integration-test concurrent last-admin demotion and deactivation in `backend/src/test/java/io/k9ops/integration/user/LastAdminConcurrencyIT.java`.
- [X] T074 [P] [US3] Integration-test self-role-change and self-reactivation refusal in `backend/src/test/java/io/k9ops/integration/user/SelfChangeIT.java`.

### Implementation for User Story 3

- [X] T075 [US3] Implement `backend/src/main/java/io/k9ops/application/user/UserAdminService.java` list/get methods with `ADMIN` authorization per `data-model.md` (`users.role`, `users.active`, `users.email`, `users.display_name`).
- [X] T076 [US3] Implement `backend/src/main/java/io/k9ops/web/api/UserAdminController.java` list/get endpoints with paging, search, role/active filters and sort per `data-model.md` (`users.email`, `users.role`, `users.active`).
- [X] T077 [US3] Implement `backend/src/main/java/io/k9ops/application/policy/SystemPolicyService.java` read behavior with `ADMIN` authorization per `data-model.md` (`system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`).
- [X] T078 [US3] Implement `backend/src/main/java/io/k9ops/web/api/SettingsController.java` GET behavior per `data-model.md` (`system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`, `system_settings.installation_completed_at`).
- [X] T079 [US3] Implement the last-active-admin guard with row locks and a domain conflict in `backend/src/main/java/io/k9ops/application/user/LastAdminGuard.java` per `data-model.md` (`users.role`, `users.active`, `users.version`).
- [X] T080 [US3] Implement the self-change guard in `backend/src/main/java/io/k9ops/application/user/SelfChangeGuard.java` per `data-model.md` (`users.role`, `users.active`).
- [X] T081 [US3] Add role-aware navigation and admin route guards in `frontend/src/router/index.ts` and `frontend/src/components/AppShell.vue` per `data-model.md` (`users.role`).
- [X] T082 [US3] Implement the read-only user list in `frontend/src/views/UsersView.vue` per `data-model.md` (`users.email`, `users.display_name`, `users.role`, `users.active`).
- [X] T083 [US3] Emit `AUTHZ_DENIED` audit records from service-level authorization failures per `data-model.md` (`audit_events.action`, `audit_events.severity`, `audit_events.outcome`).
- [X] T084 [US3] Add front-end tests for role-aware navigation and admin-route refusal in `frontend/tests/unit/rbac.spec.ts`.

**Checkpoint**: Roles are enforced by the backend and reflected in the interface.

---

## Phase 6: User Story 4 - Manage users and account lifecycle (Priority: P2)

**Goal**: Administrator user creation, editing, temporary passwords, password resets, deactivation and reactivation without deletion.

**Independent Test**: Create an `OPERATOR`, sign in with the one-time password, change it, deactivate the account, and confirm sign-in and existing sessions fail.

### Tests for User Story 4

- [X] T085 [P] [US4] Unit-test user creation, email normalization, password policy and temporary-password marking in `backend/src/test/java/io/k9ops/unit/user/UserAdminServiceTest.java` per `data-model.md` (`users.email`, `users.display_name`, `users.must_change_password`).
- [X] T086 [P] [US4] Integration-test duplicate email, email correction, password reset, deactivation and reactivation in `backend/src/test/java/io/k9ops/integration/user/UserLifecycleIT.java`.
- [X] T087 [P] [US4] Integration-test user lifecycle audit records and absence of delete/self-registration paths in `backend/src/test/java/io/k9ops/security/UserAuditIT.java`.

### Implementation for User Story 4

- [X] T088 [US4] Implement `createUser` in `backend/src/main/java/io/k9ops/application/user/UserAdminService.java` with a generated one-time temporary password, `must_change_password` and audit per `data-model.md` (`users.id`, `users.email`, `users.display_name`, `users.role`, `users.active`, `users.password_hash`, `users.must_change_password`, `users.password_changed_at`, `users.version`).
- [X] T089 [US4] Implement `updateUser` in `backend/src/main/java/io/k9ops/application/user/UserAdminService.java` for display name, email and role with optimistic version checks and session revocation on email change per `data-model.md` (`users.email`, `users.display_name`, `users.role`, `users.version`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`).
- [X] T090 [US4] Implement `deactivate` and `reactivate` in `backend/src/main/java/io/k9ops/application/user/UserAdminService.java` with last-admin and self-change guards per `data-model.md` (`users.active`, `users.role`, `users.version`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`).
- [X] T091 [US4] Implement `resetPassword` in `backend/src/main/java/io/k9ops/application/user/UserAdminService.java` with a new temporary password, `must_change_password` and session revocation per `data-model.md` (`users.password_hash`, `users.must_change_password`, `users.password_changed_at`, `user_sessions.revoked_at`, `user_sessions.revoke_reason`).
- [X] T092 [US4] Implement `backend/src/main/java/io/k9ops/application/user/TemporaryPasswordGenerator.java` using cryptographically secure randomness and the Argon2id hash path per `data-model.md` (`users.password_hash`).
- [X] T093 [US4] Add create, update, deactivate, reactivate and password-reset endpoints to `backend/src/main/java/io/k9ops/web/api/UserAdminController.java` per `data-model.md` (`users.email`, `users.display_name`, `users.role`, `users.active`, `users.version`).
- [X] T094 [US4] Complete `frontend/src/views/UsersView.vue` with search, create, edit, deactivate, reactivate and password-reset actions.
- [X] T095 [US4] Create `frontend/src/views/UserFormView.vue` for create/edit with email, display name and role validation per `data-model.md` (`users.email`, `users.display_name`, `users.role`).
- [X] T096 [US4] Implement a one-time temporary-password display in `frontend/src/components/TemporaryPasswordDialog.vue` with no retrieval after dismissal per `data-model.md` (`users.must_change_password`).
- [X] T097 [US4] Emit `USER_CREATED`, `USER_UPDATED`, `USER_ROLE_CHANGED`, `USER_DEACTIVATED`, `USER_REACTIVATED`, `USER_PASSWORD_RESET` audit events per `data-model.md` (`audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.target_id`, `audit_events.outcome`).
- [X] T098 [US4] Add front-end tests for user creation, edit, deactivation and the one-time password dialog in `frontend/tests/unit/users.spec.ts`.

**Checkpoint**: Multiple users with distinct roles can be managed without shared accounts or deletion.

---

## Phase 7: User Story 5 - Protect privileged accounts with multi-factor authentication (Priority: P2)

**Goal**: TOTP enrollment, challenge, policy enforcement, administrative reset and host-level break-glass recovery.

**Independent Test**: With MFA required, sign in as an unenrolled administrator, complete enrollment, sign out, and confirm a valid code is required at the next sign-in.

### Tests for User Story 5

- [X] T099 [P] [US5] Unit-test RFC 6238 vectors, ±1 step skew and invalid codes in `backend/src/test/java/io/k9ops/unit/auth/TotpServiceTest.java` per `data-model.md` (`users.mfa_secret_ref`).
- [X] T100 [P] [US5] Integration-test enrollment, challenge, policy on/off and session-state transitions in `backend/src/test/java/io/k9ops/integration/auth/MfaIT.java`.
- [X] T101 [P] [US5] Integration-test administrative MFA reset, CLI `admin reset-password`, CLI `admin unlock` and the audited break-glass paths in `backend/src/test/java/io/k9ops/integration/auth/AdminRecoveryIT.java`.
- [X] T102 [P] [US5] Security-test that no TOTP seed, code or secret reference appears in logs, audit, errors or database rows in `backend/src/test/java/io/k9ops/security/MfaSecretLeakIT.java`.

### Implementation for User Story 5

- [X] T103 [US5] Implement `backend/src/main/java/io/k9ops/application/auth/MfaService.java` for enrollment start, verification, challenge and reset per `data-model.md` (`users.mfa_enabled`, `users.mfa_secret_ref`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`, `system_settings.mfa_required_for_privileged_roles`).
- [X] T104 [US5] Define the TOTP secret path conventions and provider calls in `backend/src/main/java/io/k9ops/application/auth/MfaSecretPaths.java` per `data-model.md` (`users.mfa_secret_ref`).
- [X] T105 [US5] Add MFA enrollment and verification endpoints to `backend/src/main/java/io/k9ops/web/api/AuthController.java` per `data-model.md` (`user_sessions.state`, `users.mfa_enabled`).
- [X] T106 [US5] Implement `backend/src/main/java/io/k9ops/cli/AdminRecoveryCommand.java` for `admin reset-mfa`, `admin reset-password` and `admin unlock` with interactive confirmation and `USER_MFA_RESET`, `USER_PASSWORD_RESET` and `USER_UNLOCKED` audit actions per `data-model.md` (`users.mfa_enabled`, `users.mfa_secret_ref`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`, `user_sessions.revoke_reason`, `login_attempts.subject_hash`).
- [X] T107 [US5] Add the administrator MFA-reset endpoint in `backend/src/main/java/io/k9ops/application/user/UserAdminService.java` and `backend/src/main/java/io/k9ops/web/api/UserAdminController.java` per `data-model.md` (`users.mfa_enabled`, `users.mfa_secret_ref`, `users.mfa_enrolled_at`, `users.mfa_enrollment_started_at`, `user_sessions.revoke_reason`).
- [X] T108 [US5] Implement pending-MFA housekeeping in `backend/src/main/java/io/k9ops/application/auth/MfaHousekeeping.java` per `data-model.md` (`users.mfa_secret_ref`, `users.mfa_enrollment_started_at`).
- [X] T109 [US5] Implement `frontend/src/views/MfaEnrollmentView.vue` with the one-time secret, otpauth URI and code confirmation.
- [X] T110 [US5] Implement `frontend/src/views/MfaChallengeView.vue` for the post-password TOTP step per `data-model.md` (`user_sessions.state`).
- [X] T111 [US5] Add voluntary MFA enrollment and reset status to `frontend/src/views/ProfileView.vue` per `data-model.md` (`users.mfa_enabled`).
- [X] T112 [US5] Emit `MFA_ENROLLED`, `USER_MFA_RESET` and `SECRET_ACCESSED` audit events per `data-model.md` (`audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.details_json`).
- [X] T113 [US5] Add MFA state routing and enrollment enforcement to `frontend/src/router/index.ts` and `frontend/src/stores/auth.ts` per `data-model.md` (`system_settings.mfa_required_for_privileged_roles`, `user_sessions.state`).
- [X] T114 [US5] Document the break-glass MFA, password-reset and lockout-clearing recovery procedures in `docs/operations/recovery.md` per `data-model.md` (`users.mfa_secret_ref`).
- [X] T115 [US5] Add front-end tests for MFA enrollment, challenge and reset in `frontend/tests/unit/mfa.spec.ts`.

**Checkpoint**: Privileged users cannot reach full access without MFA, and the only administrator has an audited recovery path.

---

## Phase 8: User Story 6 - Configure instance-wide policy (Priority: P3)

**Goal**: Policy read/update, secure defaults, single-operator confirmation and warning, optimistic locking and audit.

**Independent Test**: Change the MFA requirement and single-operator switch, confirm defaults, validation, warning, audit and non-admin refusal.

### Tests for User Story 6

- [X] T116 [P] [US6] Unit-test policy defaults, ranges and confirmation requirements in `backend/src/test/java/io/k9ops/unit/policy/SystemPolicyServiceTest.java` per `data-model.md` (`system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`, `system_settings.audit_retention_days`).
- [X] T117 [P] [US6] Integration-test settings update, version conflict, invalid values and non-admin refusal in `backend/src/test/java/io/k9ops/integration/policy/SettingsIT.java`.
- [X] T118 [P] [US6] Integration-test `POLICY_CHANGED` audit before/after values, `HIGH` severity on single-operator toggles, and redaction in `backend/src/test/java/io/k9ops/security/PolicyAuditIT.java`.

### Implementation for User Story 6

- [X] T119 [US6] Implement update and validation behavior in `backend/src/main/java/io/k9ops/application/policy/SystemPolicyService.java` for every MVP mutable setting; `system_settings.execution_log_retention_days` remains an unexposed Phase 2 column, per `data-model.md` (`system_settings.single_operator_mode`, `system_settings.mfa_required_for_privileged_roles`, `system_settings.audit_retention_days`, `system_settings.check_retention_days`, `system_settings.finding_stale_after_seconds`, `system_settings.finding_retention_days`, `system_settings.sbom_stale_after_seconds`, `system_settings.ephemeral_resource_retention_days`, `system_settings.push_reporting_interval_seconds`, `system_settings.version`).
- [X] T120 [US6] Implement the single-operator toggle with the `ENABLE SINGLE-OPERATOR MODE` confirmation for enabling, persistent warning state, and a `POLICY_CHANGED` audit event with severity `HIGH` on enable or disable per `data-model.md` (`system_settings.single_operator_mode`, `system_settings.version`, `audit_events.severity`).
- [X] T121 [US6] Add PUT and single-operator endpoints to `backend/src/main/java/io/k9ops/web/api/SettingsController.java` per `data-model.md` (`system_settings.version`, `system_settings.updated_by_user_id`).
- [X] T122 [US6] Implement `frontend/src/views/SettingsView.vue` for policy review and updates.
- [X] T123 [US6] Implement the persistent single-operator warning banner in `frontend/src/components/AppShell.vue` for all authenticated users, and verify non-admins see only the boolean warning and cannot access `/admin/settings`, per `data-model.md` (`system_settings.single_operator_mode`).
- [X] T124 [US6] Emit `POLICY_CHANGED` audit records with `severity = 'HIGH'` for single-operator toggles and redacted before/after values per `data-model.md` (`audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.details_json`).
- [X] T125 [US6] Add front-end tests for policy forms, confirmation, non-admin warning visibility and warning display in `frontend/tests/unit/settings.spec.ts`.

**Checkpoint**: Policy is configurable, validated, audited and visibly warns when single-operator mode is enabled.

---

## Phase 9: User Story 7 - Review an immutable, redacted audit trail (Priority: P2)

**Goal**: Administrator audit query, immutable records, correlation and redaction.

**Independent Test**: Perform installation, authentication, refusal, user, MFA and policy events, query the trail, confirm actor/action/outcome/target/correlation, and confirm no record can be updated or deleted.

### Tests for User Story 7

- [X] T126 [P] [US7] Integration-test audit query filters (including severity), pagination and `ADMIN`-only access in `backend/src/test/java/io/k9ops/integration/audit/AuditQueryIT.java`.
- [X] T127 [P] [US7] Integration-test that `UPDATE` and ordinary `DELETE` are rejected and only the retention role is exempt in `backend/src/test/java/io/k9ops/integration/audit/AuditImmutabilityIT.java`.
- [X] T128 [P] [US7] Security-test redaction of passwords, temporary passwords, TOTP seeds, session tokens and secret references in `backend/src/test/java/io/k9ops/security/AuditRedactionIT.java`.

### Implementation for User Story 7

- [X] T129 [US7] Implement `backend/src/main/java/io/k9ops/application/audit/AuditQueryService.java` with time, actor, action, severity, target and outcome filters plus pagination per `data-model.md` (`audit_events.id`, `audit_events.occurred_at`, `audit_events.correlation_id`, `audit_events.actor_type`, `audit_events.actor_user_id`, `audit_events.action`, `audit_events.severity`, `audit_events.target_type`, `audit_events.target_id`, `audit_events.outcome`).
- [X] T130 [US7] Implement `backend/src/main/java/io/k9ops/web/api/AuditController.java` with the `ADMIN`-only read endpoint per `data-model.md` (`audit_events.id`, `audit_events.occurred_at`, `audit_events.action`, `audit_events.severity`, `audit_events.outcome`).
- [X] T131 [US7] Implement `frontend/src/views/AuditView.vue` with filters, pagination and redacted detail display per `data-model.md` (`audit_events.occurred_at`, `audit_events.action`, `audit_events.severity`, `audit_events.actor_type`, `audit_events.target_type`, `audit_events.outcome`, `audit_events.details_json`).
- [X] T132 [US7] Propagate a correlation ID through HTTP requests, background jobs and CLI actions into `backend/src/main/java/io/k9ops/application/audit/AuditService.java` per `data-model.md` (`audit_events.correlation_id`).
- [X] T133 [US7] Enforce the `USER`, `SERVICE`, `SYSTEM` and `UNAUTHENTICATED` actor rules in `backend/src/main/java/io/k9ops/application/audit/AuditService.java` per `data-model.md` (`audit_events.actor_type`, `audit_events.actor_user_id`, `audit_events.actor_service_id`).
- [X] T134 [US7] Display the configured audit retention in the policy view without implementing purge, per `data-model.md` (`system_settings.audit_retention_days`).
- [X] T135 [US7] Add front-end audit filter and redaction tests in `frontend/tests/unit/audit.spec.ts`.

**Checkpoint**: The audit trail is readable, attributable, correlation-linked, redacted and immutable through the application.

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: Final hardening, documentation, contract validation and release readiness.

- [X] T136 [P] Review and update `docs/security/threat-model-auth.md` against the implemented controls.
- [X] T137 [P] Complete the install and recovery runbooks in `docs/operations/install.md` and `docs/operations/recovery.md`.
- [X] T138 [P] Add an OpenAPI contract comparison test in `backend/src/test/java/io/k9ops/contract/OpenApiContractTest.java` against `specs/001-install-auth-foundation/contracts/openapi.yaml`.
- [X] T139 [P] Add optional accessibility baseline checks for the auth and admin views in `frontend/tests/e2e/accessibility.spec.ts`; these are quality checks, not a release gate.
- [X] T140 [P] Add plan-level performance smoke tests for login, session validation and audit queries in `backend/src/test/java/io/k9ops/performance/SmokePerformanceTest.java`; these are engineering quality gates, not spec acceptance criteria.
- [X] T141 [P] Complete the SBOM, image signing, Trivy and Gitleaks gates in `.github/workflows/ci.yml`.
- [X] T142 [P] Add architecture, installation and recovery links to `README.md` and record any necessary ADR in `docs/adr/`.
- [X] T143 [P] Run the Compose quickstart scenarios from `specs/001-install-auth-foundation/quickstart.md`, including `docker inspect` hardening checks, production TLS/`Secure`-cookie verification, loopback insecure-cookie guard, an upgrade-preservation check, and elapsed-time checks for SC-001 (10 min), SC-009 (2 min) and SC-012 (3 min), and record results.
- [ ] T144 Run the Kubernetes quickstart scenarios from `specs/001-install-auth-foundation/quickstart.md`, including TLS Ingress/`Secure`-cookie verification, an upgrade-preservation check, and elapsed-time checks for SC-001 (10 min), SC-009 (2 min) and SC-012 (3 min), and record results.
- [X] T145 Run the full unit, integration, contract, security and end-to-end suites and record results and timing measurements in `specs/001-install-auth-foundation/quickstart.md`.
- [X] T146 [P] Review all error messages and logs for account enumeration, secret leakage and stack-trace exposure in `backend/src/main/java/io/k9ops/web/error/ApiExceptionHandler.java` and `backend/src/main/resources/logback-spring.xml`.
- [X] T147 [P] Review `backend/src/main/resources/db/migration/` and verify every constrained field citation against `data-model.md`.
- [X] T148 [P] Remove TODOs, dead code and temporary diagnostics from `backend/src/` and `frontend/src/`; confirm no production host or real secret is referenced.
- [X] T149 [P] Add a log-redaction integration test in `backend/src/test/java/io/k9ops/security/LogRedactionIT.java` that exercises `SecretRedactor` through the Logback converter.
- [X] T150 Run the final Constitution compliance review and record the result in `docs/security/threat-model-auth.md`.

**Checkpoint**: The feature is documented, tested, scanned and ready for implementation review.

---

## Phase 11: Evaluation Kubernetes bundle (opt-in, non-production)

**Purpose**: Give a bare Kubernetes cluster a self-contained first look without changing the production chart or the installer's trust boundary.

- [X] T151 Create the `deploy/helm/k9ops-eval/Chart.yaml`, `values.yaml` and `README.md` umbrella chart depending on the production chart, a local PostgreSQL subchart and OpenBao, explicitly marked non-production.
- [X] T152 Create the local PostgreSQL subchart in `deploy/helm/k9ops-eval/postgresql/` with a StatefulSet, Service, PVC and a `lookup`-preserved random credential Secret named `k9ops-db`.
- [X] T153 Wire OpenBao dev mode and the install-time root-token Secret `k9ops-openbao` in `deploy/helm/k9ops-eval/templates/openbao-secret.yaml`, failing closed when the token is missing or mismatched.
- [X] T154 Add optional `extraInitContainers`, `extraContainers` and `extraVolumes` to the production chart, then use them for a self-signed TLS proxy in the evaluation chart so `Secure` cookies and HSTS work without cert-manager.
- [X] T155 Document the evaluation bundle in `docs/operations/install.md`, `specs/001-install-auth-foundation/quickstart.md` and the chart README, including warnings, install/port-forward commands and cleanup.
- [X] T156 Validate the evaluation bundle with `helm dependency build`, `helm lint` and `helm template`; record the results in `quickstart.md`.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Starts immediately; T002–T009 can run in parallel after T001.
- **Foundational (Phase 2)**: Depends on Setup. T010–T013 define the schema; T014–T037 depend on the schema or on T001. **Blocks every user story.**
- **User Story 1 (Phase 3)**: Depends on Foundational. Can start in parallel with US2 because the foundational auth path supports installer sign-in smoke testing.
- **User Story 2 (Phase 4)**: Depends on Foundational. Can start in parallel with US1.
- **User Story 3 (Phase 5)**: Depends on US2 for authenticated roles.
- **User Story 4 (Phase 6)**: Depends on US3 for authorization and last-admin guards.
- **User Story 5 (Phase 7)**: Depends on US2 and US3 for authenticated sessions and administrator MFA reset.
- **User Story 6 (Phase 8)**: Depends on US3 for the `ADMIN`-only policy surface.
- **User Story 7 (Phase 9)**: Depends on US1, US2, US4, US5 and US6 for complete event coverage; authentication-only audit queries can start after US2.
- **Polish (Phase 10)**: Depends on the desired user stories being complete.

### Within Each User Story

1. Write the tests and confirm they fail.
2. Implement domain/application logic.
3. Implement HTTP or CLI adapters.
4. Implement the front-end view and routing.
5. Add audit assertions.
6. Stop at the checkpoint and validate the story independently.

### Parallel Opportunities

- Setup: T002–T009.
- Foundational: T014–T015, T017–T022, T025–T026.
- US1 tests: T038–T041.
- US2 tests: T052–T056.
- US3 tests: T072–T074.
- US4 tests: T085–T087.
- US5 tests: T099–T102.
- US6 tests: T116–T118.
- US7 tests: T126–T128.
- Once Foundational is complete, US1 and US2 can run in parallel; after US2, US3 can run, then US4/US5/US6 in parallel; US7 follows the stories whose events it verifies. Keep T031/T033/T034 and their US2 extensions T062/T058/T067 single-owner to avoid file conflicts.

---

## Parallel Example: User Story 1

```bash
# Launch the US1 tests together:
Task: "Unit-test installer validation and atomicity in backend/src/test/java/io/k9ops/unit/install/InstallationServiceTest.java"
Task: "Integration-test installer success/refusal/persistence in backend/src/test/java/io/k9ops/integration/install/InstallerIT.java"
Task: "Contract-test CLI prompts and exit codes in backend/src/test/java/io/k9ops/contract/InstallerCliTest.java"
Task: "Integration-test health/readiness in backend/src/test/java/io/k9ops/integration/HealthIT.java"
```

## Parallel Example: User Story 2

```bash
# Launch the US2 tests together:
Task: "Unit-test authentication and lockout in backend/src/test/java/io/k9ops/unit/auth/AuthenticationServiceTest.java"
Task: "Integration-test login and failure paths in backend/src/test/java/io/k9ops/integration/auth/LoginIT.java"
Task: "Integration-test session lifecycle in backend/src/test/java/io/k9ops/integration/auth/SessionIT.java"
Task: "Integration-test CSRF and headers in backend/src/test/java/io/k9ops/security/CsrfSecurityIT.java"
Task: "Playwright-test sign-in and sign-out in frontend/tests/e2e/auth.spec.ts"
```

## Parallel Example: User Story 3

```bash
# Launch the US3 tests together:
Task: "Integration-test RBAC denials in backend/src/test/java/io/k9ops/security/RbacIT.java"
Task: "Integration-test last-admin concurrency in backend/src/test/java/io/k9ops/integration/user/LastAdminConcurrencyIT.java"
Task: "Integration-test self-change refusal in backend/src/test/java/io/k9ops/integration/user/SelfChangeIT.java"
```

## Parallel Example: User Story 4

```bash
# Launch the US4 tests together:
Task: "Unit-test user creation and password policy in backend/src/test/java/io/k9ops/unit/user/UserAdminServiceTest.java"
Task: "Integration-test user lifecycle in backend/src/test/java/io/k9ops/integration/user/UserLifecycleIT.java"
Task: "Integration-test user lifecycle audit in backend/src/test/java/io/k9ops/security/UserAuditIT.java"
```

## Parallel Example: User Story 5

```bash
# Launch the MFA tests together:
Task: "Unit-test TOTP vectors and skew in backend/src/test/java/io/k9ops/unit/auth/TotpServiceTest.java"
Task: "Integration-test MFA enrollment/challenge in backend/src/test/java/io/k9ops/integration/auth/MfaIT.java"
Task: "Integration-test MFA reset, password reset and unlock break-glass paths in backend/src/test/java/io/k9ops/integration/auth/AdminRecoveryIT.java"
Task: "Security-test MFA secret leakage in backend/src/test/java/io/k9ops/security/MfaSecretLeakIT.java"
```

## Parallel Example: User Story 6

```bash
# Launch the US6 tests together:
Task: "Unit-test policy validation in backend/src/test/java/io/k9ops/unit/policy/SystemPolicyServiceTest.java"
Task: "Integration-test settings updates and conflict handling in backend/src/test/java/io/k9ops/integration/policy/SettingsIT.java"
Task: "Integration-test policy audit redaction in backend/src/test/java/io/k9ops/security/PolicyAuditIT.java"
```

## Parallel Example: User Story 7

```bash
# Launch the US7 tests together:
Task: "Integration-test audit queries in backend/src/test/java/io/k9ops/integration/audit/AuditQueryIT.java"
Task: "Integration-test audit immutability in backend/src/test/java/io/k9ops/integration/audit/AuditImmutabilityIT.java"
Task: "Security-test audit redaction in backend/src/test/java/io/k9ops/security/AuditRedactionIT.java"
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. Complete Phase 1: Setup.
2. Complete Phase 2: Foundational.
3. Complete Phase 3: US1.
4. **STOP and VALIDATE**: Run the installer from an empty database, confirm the administrator/settings/Herd/audit, sign in through the foundational auth path, restart, and confirm the installer refuses a second run.
5. This yields a deployable, installed instance. US2 is required before treating the authentication surface as feature-complete.

### Incremental Delivery

1. Setup + Foundational → schema and security foundation.
2. US1 → deployable instance and first administrator.
3. US2 → complete authentication and session security.
4. US3 → role enforcement.
5. US4 + US5 → user lifecycle and MFA.
6. US6 → policy configuration.
7. US7 → audit review.
8. Polish → release readiness.

### Parallel Team Strategy

- After Foundational, assign one developer to US1 (installer/deployment) and one to US2 (authentication/session).
- After US2, implement US3 (roles) before parallelizing US4, US5 and US6.
- Assign US7 after the event-producing stories are stable.
- Keep the migration tasks and `backend/src/main/java/io/k9ops/config/SecurityConfig.java` single-owner to avoid file conflicts.

---

## Data-Model Constraint Coverage

Every constrained field below is cited in an implementing task in this file. The migration tasks T010–T013 are the canonical schema citations; later service tasks repeat the fields they enforce.

| Entity | Constrained fields | Implementing task(s) |
|---|---|---|
| `users` | `id`, `email`, `display_name`, `password_hash`, `role`, `mfa_enabled`, `mfa_secret_ref`, `mfa_enrolled_at`, `mfa_enrollment_started_at`, `must_change_password`, `password_changed_at`, `active`, `created_at`, `updated_at`, `version` | T010, T014, T017, T033, T042, T058, T088–T091 |
| `system_settings` | `id`, `single_operator_mode`, `mfa_required_for_privileged_roles`, `audit_retention_days`, `check_retention_days`, `finding_stale_after_seconds`, `finding_retention_days`, `sbom_stale_after_seconds`, `ephemeral_resource_retention_days`, `push_reporting_interval_seconds`, `execution_log_retention_days`, `installation_completed_at`, `updated_by_user_id`, `updated_at`, `version` | T010, T015, T020, T077, T078, T119–T121 |
| `service_principals` | `id`, `name`, `kind`, `scopes_json`, `secret_ref`, `active`, `created_at`, `updated_at` | T011 |
| `herds` | `id`, `slug`, `name`, `description`, `is_system_managed`, `push_reporting_interval_seconds`, `health_status`, `health_reason`, `created_at`, `updated_at`, `version` | T011, T015, T022, T042 |
| `herd_environments` | `id`, `herd_id`, `slug`, `name`, `kind`, `ephemeral`, `reachability_mode`, `lifecycle_state`, `require_staging_validation`, `push_reporting_interval_seconds`, `health_status`, `health_reason`, `created_at`, `updated_at`, `version` | T011, T015, T022, T042 |
| `audit_events` | `id`, `occurred_at`, `correlation_id`, `actor_type`, `actor_user_id`, `actor_service_id`, `action`, `severity`, `target_type`, `target_id`, `herd_id`, `herd_environment_id`, `maintenance_operation_id`, `outcome`, `single_operator_override`, `details_json` | T011, T013, T015, T021, T028, T032, T051, T068, T083, T097, T106, T112, T124, T129–T133 |
| `user_sessions` | `id`, `user_id`, `token_hash`, `state`, `created_at`, `last_seen_at`, `idle_expires_at`, `absolute_expires_at`, `revoked_at`, `revoke_reason`, `created_ip`, `user_agent`, `version` | T012, T014, T018, T029, T030, T060, T061, T062, T106, T107 |
| `login_attempts` | `id`, `subject_hash`, `source_hash`, `occurred_at`, `successful` | T012, T019, T057, T069, T106 |

---

## Notes

- `[P]` tasks use different files and no incomplete dependency.
- Tests are written before implementation and must fail first.
- Commit after each task or logical group.
- Do not bypass the full test suite or the negative-security cases.
- No task may introduce a default administrator, plaintext secret or unauthenticated setup endpoint.

---

## Implementation Status

- **Completed**: T001–T143 and T145–T156. All automated suites pass (33
  surefire, 45 failsafe, 11 front-end unit tests). The Compose installation and
  the evaluation Helm bundle were exercised end-to-end, including MFA,
  restart-preservation, TLS and Secure cookies.
- **Pending**: T144 (live Kubernetes quickstart). The chart is linted and
  rendered, but no cluster with external PostgreSQL and OpenBao was available in
  this environment. Run the §4 quickstart before a production release.
- The Playwright suites are authored but require a deployed stack and
  `K9OPS_E2E_EMAIL`/`K9OPS_E2E_PASSWORD`; run them as part of the live release
  check.
