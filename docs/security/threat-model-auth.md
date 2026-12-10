# Threat Model: Installation, Authentication and Identity

**Feature**: `001-install-auth-foundation`
**Specification**: [spec.md](../../specs/001-install-auth-foundation/spec.md)
**Plan**: [plan.md](../../specs/001-install-auth-foundation/plan.md)
**Status**: Draft for implementation review
**Date**: 2026-12-10

## 1. Purpose and scope

This threat model covers the first K9Ops trust boundary: installation, first-administrator creation, local authentication, sessions, user administration, TOTP MFA, system policy and the audit trail. It is required by Constitution Principle II before implementing a new trust boundary.

In scope:

- The interactive CLI installer and administrative recovery commands.
- The browser-to-web-application boundary.
- The application-to-PostgreSQL boundary.
- The application-to-secrets-provider boundary.
- The audit trail and its redaction.

Out of scope:

- Managed-infrastructure operations, SSH, remote execution and maintenance workflows.
- OIDC, SAML, social login and enterprise identity federation.
- Email delivery, SMS, WebAuthn/passkeys and recovery codes.
- High availability, multi-region replication and external SIEM streaming.
- AI-assisted features and any AI provider integration.

## 2. Assets

| Asset | Why it matters |
|---|---|
| Administrator credentials | Compromise grants full control of the installation. |
| Password hashes | Offline cracking could reveal user passwords. |
| Session tokens | Theft allows impersonation until revocation or expiry. |
| TOTP seeds | Theft defeats the second factor. |
| Temporary passwords | One-time access to a new or reset account. |
| Audit trail | Evidence of authentication, authorization, policy and user-lifecycle events. |
| System policy | Governs MFA enforcement, retention and single-operator mode. |
| Instance availability | Loss of access can prevent observation of managed infrastructure. |

## 3. Trust boundaries and data flows

```text
Operator terminal
   │  interactive prompts (password never echoed)
   ▼
CLI installer / recovery ──────────────► PostgreSQL (users, policy, Herd, audit)
   │                                      ▲
   └──────────► Secrets provider          │
                 (TOTP seeds)             │
                                          │
Browser ──HTTPS──► Reverse proxy ──► Web application
   │                                   │
   │  session cookie + CSRF header     ├──► PostgreSQL (sessions, users, audit)
   └───────────────────────────────────└──► Secrets provider (TOTP seeds only)
```

Trust boundaries:

1. **Operator terminal to CLI**: the operator is assumed to have deployment-level access. The terminal and shell history are not trusted with secrets.
2. **Browser to web application**: the network and browser are untrusted. Except for the documented public authentication entry points (`/api/v1/auth/csrf` and `/api/v1/auth/login`), every request is authenticated, authorized and CSRF-protected. Restricted-session steps for MFA and password change require the limited session issued by sign-in and expose no protected data. Password-reset initiation is not part of this feature; if added later, it must follow the same public-entry-point constraints.
3. **Web application to PostgreSQL**: the database is trusted for integrity but must not hold raw secrets. The application role is least-privileged.
4. **Web application to secrets provider**: the provider is the only holder of TOTP seeds. The application holds a scoped token.
5. **Application to audit store**: application code can append but cannot update or delete audit records.

## 4. Actors

| Actor | Capability |
|---|---|
| Unauthenticated visitor | Can reach public health endpoints and the documented sign-in and CSRF-bootstrap entry points. |
| Authenticated `VIEWER` | Read-only access to permitted information. |
| Authenticated `OPERATOR` | Operational capabilities as later features introduce them; no user or policy administration in this feature. |
| Authenticated `ADMIN` | Full control, including users, roles, policy and audit review. |
| Deployment operator | Can run the installer and recovery CLI with database and secrets access. |
| Malicious network client | Can attempt credential stuffing, brute force, session theft, CSRF or denial of service. |
| Compromised dependency | Could attempt to read secrets, alter audit or bypass authorization. |

## 5. Threats and mitigations

### T1 — First-visitor takeover during installation

**Threat**: An attacker reaches a fresh instance before the operator and creates the first administrator.

**Mitigations**:

- No HTTP setup endpoint exists.
- The only creation path is the CLI installer, which requires deployment-level database and secrets access.
- The installer rejects a non-interactive terminal and a password supplied as an argument.
- Installation is a single transaction and refuses if an installation already exists.
- `INSTALL_REFUSED` is audited.

**Residual risk**: An attacker with deployment-level access is already inside the trust boundary.

### T2 — Default or hardcoded credentials

**Threat**: A shared or factory credential is discovered and used.

**Mitigations**:

- No default administrator, database password or secrets token is embedded in source, images or manifests.
- The installer requires operator-supplied credentials.
- Deployment examples require explicit secret configuration and fail closed when absent.

### T3 — Credential stuffing and brute force

**Threat**: An attacker guesses passwords or replays breached credentials.

**Mitigations**:

- Argon2id with OWASP-aligned parameters.
- Generic authentication failure for unknown email and wrong password.
- Dummy hash verification for unknown accounts to reduce timing signal.
- Five failures in fifteen minutes for the same subject or source trigger a fifteen-minute refusal.
- Source-based throttling also applies to unknown accounts, preventing enumeration by lockout.
- Successful and failed authentication are audited.

**Residual risk**: A distributed attack from many sources can still consume Argon2 CPU. Deployment-level rate limiting and monitoring are recommended.

### T4 — Session hijacking and fixation

**Threat**: An attacker steals or fixes a session token.

**Mitigations**:

- 256-bit random session tokens; only a SHA-256 hash is stored in PostgreSQL.
- `HttpOnly`, `Secure`, `SameSite=Strict` cookies in production, with an explicitly enabled, loopback-bound development exception.
- Production TLS terminates at the reverse proxy/Ingress with HSTS; authenticated traffic is never served over plaintext.
- Session rotation on sign-in and every state transition.
- Idle and absolute expiry; immediate revocation on logout, password change/reset, deactivation, MFA reset and break-glass.
- Role and active status are read from PostgreSQL on every authenticated request.
- Authenticated responses are not cached.

**Residual risk**: Malware on the user's device can still read the browser session or authenticator.

### T5 — Cross-site request forgery

**Threat**: A malicious site causes an authenticated browser to perform a state-changing request.

**Mitigations**:

- Spring Security CSRF protection with a double-submit cookie and `X-XSRF-TOKEN` header.
- `SameSite=Strict` session cookie.
- State-changing requests require the CSRF header.
- CORS is disabled unless explicitly configured; no wildcard origin.

### T6 — Privilege escalation

**Threat**: A `VIEWER` or `OPERATOR` obtains administrative capability, or a user changes their own role.

**Mitigations**:

- Backend authorization on every protected application service, not only in the UI.
- `ADMIN`-only user, policy and audit administration.
- Users cannot change their own role, reactivate themselves or grant privileges.
- The last active administrator cannot be demoted or deactivated; the check locks all active administrator rows.
- Negative tests assert `403` and `AUTHZ_DENIED`.

**Residual risk**: A compromised `ADMIN` session is equivalent to administrative access until revoked.

### T7 — MFA bypass or lockout

**Threat**: An attacker bypasses the second factor, or the only administrator loses their authenticator and is locked out.

**Mitigations**:

- TOTP is required for privileged roles by default.
- The secret is stored only in the secrets provider; the database holds an opaque reference.
- A valid code is required to activate enrollment.
- Invalid codes produce a generic failure and are audited.
- An administrator can reset another user's MFA.
- The only administrator's MFA can be reset through an audited host-level CLI requiring deployment access.

**Residual risk**: TOTP is phishing-resistant only to a limited degree; WebAuthn is deferred.

### T8 — Secret leakage

**Threat**: Passwords, temporary passwords, session tokens or TOTP seeds appear in logs, errors, audit records, shell history or the database.

**Mitigations**:

- Argon2id hashes only in the database.
- Session token hashes only in the database.
- TOTP seeds only through `SecretsProvider`.
- No password CLI arguments or stdin piping; non-echoing prompt.
- Centralized `SecretRedactor` for logs and audit, wired into Logback through `RedactingMessageConverter` and `logback-spring.xml`.
- Authentication request bodies are never logged.
- Error responses are generic and contain no stack traces or secrets.
- Automated tests scan database rows, logs, audit records and error responses for secret material.

### T9 — Audit tampering or loss

**Threat**: An attacker or bug alters or deletes audit records to hide activity.

**Mitigations**:

- PostgreSQL trigger rejects `UPDATE` and blocks `DELETE` except for the dedicated retention role.
- Application code has no mutation endpoint.
- Retention purge is a separate role and procedure, out of scope for this feature.
- Every event has a correlation ID, actor, action, severity, UTC time, outcome and target.
- Single-operator toggles are recorded with severity `HIGH` and are filterable.
- Audit queries are `ADMIN`-only and read-only.

**Residual risk**: A database superuser can disable the trigger. Database-role separation and backups are deployment controls.

### T10 — Installer or recovery command misuse

**Threat**: A person with shell access resets MFA or passwords, or clears a lockout, without authorization.

**Mitigations**:

- CLI actions require deployment-level access (database access and, where applicable, secrets-provider access).
- Interactive confirmation names the target.
- Every CLI action is audited with actor `SYSTEM` and `details_json.channel = "cli"`.
- The CLI is not exposed through a Service or Ingress.
- Recovery removes existing sessions and forces re-enrollment or a password change; `admin unlock` only clears the current throttle window.

**Residual risk**: Anyone with host/deployment access can already read or modify the deployment; the audit trail makes the action visible.

### T11 — Denial of service against authentication

**Threat**: Expensive Argon2 verification or login lockout is used to exhaust resources or deny access.

**Mitigations**:

- Login throttling limits repeated attempts.
- Argon2 parameters are tuned for a small VPS.
- Readiness and liveness are separate; authentication failures do not affect liveness.
- Source-based throttling is time-bounded and can be cleared by an administrator.

**Residual risk**: A large distributed attack may still degrade sign-in. An external rate-limiting proxy is a deployment option.

### T12 — Supply-chain compromise

**Threat**: A dependency or image introduces a backdoor or vulnerability.

**Mitigations**:

- Dependency and container scanning in CI.
- Secret scanning with Gitleaks.
- Reproducible builds pinned to immutable base-image digests.
- SBOM generation and image signing on release.
- Critical/High vulnerabilities block release unless an approved exception exists.

## 6. Security requirements traceability

| Requirement | Mitigation |
|---|---|
| FR-001 to FR-012 (installation) | T1, T2, T10 |
| FR-013 to FR-024 (authentication) | T3, T4, T5, T8 |
| FR-025 to FR-032 (roles) | T6 |
| FR-033 to FR-040 (user lifecycle) | T6, T8, T9 |
| FR-041 to FR-048 (MFA) | T7, T8 |
| FR-049 to FR-054 (policy) | T6, T9 |
| FR-055 to FR-060 (audit) | T8, T9 |
| FR-061 to FR-065 (deployment) | T1, T2, T10, T12 |

## 7. Residual risks accepted for this phase

- TOTP phishing and real-time relay remain possible; WebAuthn is deferred.
- A compromised administrator session grants administrative access until revoked.
- A database superuser can bypass the audit trigger; deployment role separation is the control.
- A distributed credential-stuffing attack can consume hashing capacity.
- The local encrypted secrets adapter is acceptable for development and CI, not for production.
- No email delivery means account recovery depends on an administrator or the host-level CLI.

## 8. Verification

The threat model is verified by:

- Unit tests for password policy, TOTP, session state transitions and redaction.
- Testcontainers tests for the audit trigger, unique constraints, last-admin locking and installer atomicity.
- Security tests for 401/403, CSRF, session revocation, lockout and secret leakage.
- ArchUnit tests for layer and dependency boundaries.
- Playwright tests for the browser cookie, MFA and recovery flows.
- CI scans for secrets, vulnerable dependencies and container images.

## 9. Review triggers

Revisit this threat model when any of the following is introduced:

- OIDC, SAML or another external identity provider.
- WebAuthn, passkeys or recovery codes.
- Email delivery or self-service password recovery.
- State-changing maintenance operations or remote execution.
- A new secrets provider or a change in secret storage.
- Multi-region or high-availability deployment.
- Any endpoint that can change another user's credentials without an authenticated administrator.

## 10. Implementation review and Constitution compliance

Reviewed against the implemented slice on 2026-12-10.

| Threat | Implemented control | Evidence |
|---|---|---|
| T1 installer takeover | Advisory-locked single transaction; no setup endpoint; second run refused and audited | `InstallationService`, `InstallerIT`, CLI contract tests |
| T2 credential theft | Argon2id, dummy-hash timing, generic failures, lockout | `Argon2PasswordHasher`, `AuthenticationService`, `LoginIT` |
| T3 password guessing | Subject/source hashes, five failures/fifteen minutes | `LoginThrottleService`, `LoginIT` |
| T4 session hijacking | Hashed opaque token, rotation, idle/absolute expiry, revocation | `SessionService`, `SessionIT`, `CsrfSecurityIT` |
| T5 CSRF | Double-submit CSRF cookie/header, SameSite=Strict | `SecurityConfig`, `CsrfSecurityIT` |
| T6 privilege escalation | Backend ADMIN checks, self-change guard, last-admin row locks | `UserAdminService`, `RbacIT`, `SelfChangeIT`, `LastAdminConcurrencyIT` |
| T7 account enumeration | Identical generic failure and dummy verification | `AuthenticationService`, `LoginIT` |
| T8 TOTP seed exposure | Secrets provider only, opaque reference, redaction, no plaintext in audit/DB | `MfaService`, `SecretRedactor`, `MfaSecretLeakIT`, `AuditRedactionIT` |
| T9 audit tampering | Append-only trigger; retention role excluded from the app | `V4__audit_append_only_trigger.sql`, `MigrationIT`, `AuditImmutabilityIT` |
| T10 recovery misuse | TTY and confirmation, SYSTEM audit with `channel=cli`, session revocation | `AdminRecoveryCommand`, `RecoveryService`, `AdminRecoveryIT` |
| T11 authentication DoS | Bounded Argon2 cost, throttling, separate liveness/readiness | `application.yml`, `ObservabilityConfig`, `HealthIT` |
| T12 supply chain | Gitleaks, Trivy, SBOM and image build in CI | `.github/workflows/ci.yml` |

### Constitution check (post-implementation)

| Principle | Result |
|---|---|
| I. Open Source & operator sovereignty | Pass: Apache 2.0, self-hosted, no external identity or email dependency. |
| II. Security before convenience | Pass: Argon2id, backend authorization, opaque sessions, MFA default, secrets provider, threat model. Public auth surface is limited to the contract. |
| III. Human-controlled change | Pass: no managed-infrastructure change; single-operator mode defaults off and toggles emit `HIGH` severity audit. |
| IV. Least privilege | Pass: no remote execution; scoped roles; credentials and seeds never returned after issuance. |
| V. Immutable redacted audit | Pass: database trigger plus centralized redactor; read-only ADMIN query. |
| VI. Modular monolith | Pass: ArchUnit enforces layer direction and no framework leakage into the domain. |
| VII. Kubernetes-native deployment | Pass: Compose and Helm with non-root, read-only root filesystem, limits, probes and edge TLS/HSTS. |
| VIII. Specification-driven delivery | Pass: 150 planned tasks, positive and negative tests, runbooks and this review. |

**Residual risks accepted for this slice**: host/deployment access can disable the
trigger or read OpenBao; a distributed authentication flood may degrade sign-in;
formal WCAG certification and production-scale performance certification are out
of scope. All are recorded in the plan and specification assumptions.
