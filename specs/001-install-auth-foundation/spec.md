# Feature Specification: Install, Bootstrap and User Authentication

**Feature Branch**: `001-install-auth-foundation` (suggested; no branch was created because no git hook is configured)

**Created**: 2026-12-10

**Status**: Draft

**Input**: User description: "the VISION etc... have now been established it is time to draft our first feature M-01 possibly combined with M-02 (admin credentials will be asked at install, nothing hardcoded)."

## Scope Summary

This feature combines MVP objective **M-01** (install and configure a K9Ops instance) and **M-02** (authenticate and manage multiple users with distinct permissions). They are delivered together because the first administrator is the bridge between installation and authentication: an instance is not usable until a trustworthy administrator exists, and no administrator can exist without an installation flow that creates one without hardcoded credentials.

The feature delivers the smallest complete foundation:

- a deployable instance with an interactive CLI installer that creates the first administrator,
- local authentication with secure sessions,
- the `ADMIN`, `OPERATOR` and `VIEWER` roles enforced by the backend,
- account lifecycle management,
- multi-factor authentication for privileged accounts,
- initial system-policy configuration, and
- an append-only, redacted audit trail for every security-relevant event.

It does not add inventory, checks, topology, notifications or maintenance operations.

## Clarifications

### Session 2026-12-10

- Q: How should the initial administrator be created during installation? → A: Use an interactive CLI installer that prompts for the administrator's email address, display name and password; no browser-based first-run setup, setup token or hardcoded credentials.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Install K9Ops and create the first administrator (Priority: P1)

An operator deploys a fresh K9Ops instance using a documented installation path, then runs the interactive installer command provided by the deployment package. The installer prompts for the initial administrator's email address, display name, password and confirmation, validates the input, creates the administrator atomically, applies secure defaults and creates the self-observation Herd. The operator then signs in normally through the web interface. Once an administrator exists, the installer refuses to run again.

**Why this priority**: Without a deployable instance and a trustworthy first administrator, no other capability can be used. This is the foundation of every later feature.

**Independent Test**: From an empty deployment, run the interactive installer and supply the administrator details at its prompts, then sign in through the web interface. Confirm that re-running the installer is refused and that the account, settings and audit history survive a restart. No pre-existing account or hardcoded credential is used.

**Acceptance Scenarios**:

1. **Given** a fresh installation with no users, **When** the operator runs the installation command, **Then** the command requires deployment-level access and prompts for the administrator's email address, display name, password and confirmation; the instance exposes no browser-based setup endpoint or default credentials.
2. **Given** valid installer input, **When** the operator completes the prompts, **Then** exactly one active `ADMIN` account is created, the singleton settings and the `k9ops-self` Herd are initialized, the installation is recorded as a system action, and the operator can sign in normally. If MFA is required by policy, the first sign-in is limited to MFA enrolment until enrolment completes.
3. **Given** a completed installation, **When** the installer is run again, **Then** it refuses, no additional administrator is created, and the attempt is audited.
4. **Given** invalid input, such as an invalid email address, a password below the minimum length, mismatched confirmation, or an unavailable database or secrets provider, **When** the operator completes the prompts, **Then** the installer reports a clear, non-sensitive error, exits without creating a partial account or partial settings, and can be retried.
5. **Given** two installer runs arriving concurrently, **When** both are processed, **Then** at most one administrator is created and the other run is refused.
6. **Given** a completed installation, **When** the service restarts, is redeployed, or is upgraded, **Then** the administrator, system settings and audit history remain available and the installer remains closed.
7. **Given** a running installation, **When** an unauthenticated client requests the public health endpoint, **Then** a health response is returned without revealing users, secrets, configuration or internal details.
8. **Given** the database is unavailable during installation, **When** the installer attempts to create the administrator, **Then** it fails cleanly, no partial administrator or settings are persisted, and a later retry can succeed.
9. **Given** the installer runs on a shared workstation or in a deployment job, **When** it prompts for the administrator password, **Then** the password is not echoed, not accepted as a command-line argument and not written to shell history or logs.

---

### User Story 2 - Sign in securely, keep a session and sign out (Priority: P1)

A registered user signs in with their email address and password, receives a secure session and continues working. Failed attempts do not reveal whether an account exists, repeated failures are throttled, and signing out or losing the session ends access immediately.

**Why this priority**: Authentication is the only gate between an installation and its operational data. Session handling must be trustworthy before any protected capability is exposed.

**Independent Test**: With a known active account, sign in, confirm that a protected page is reachable, sign out, and confirm that the same session can no longer be used. Attempt a wrong password and an unknown email and confirm that both produce the same response and are audited.

**Acceptance Scenarios**:

1. **Given** an active account, **When** the user signs in with the correct email and password, **Then** a new server-side session is created, the session identifier is rotated, and the user reaches the application.
2. **Given** a wrong password or an unknown email address, **When** sign-in is attempted, **Then** the same generic failure is returned in both cases, no session is created, and the failure is audited without recording the submitted password.
3. **Given** five consecutive failed attempts for the same account or source within fifteen minutes, **When** another attempt is made, **Then** further attempts are temporarily refused for fifteen minutes and the lockout is audited.
4. **Given** an idle session, **When** thirty minutes pass without activity, **Then** the session expires and the next request requires authentication.
5. **Given** any authenticated session, **When** twelve hours have passed since sign-in, **Then** the session expires even if the user remains active.
6. **Given** an authenticated user, **When** the user signs out, **Then** the server-side session is revoked, the browser cookie is cleared, and replaying the old session token fails.
7. **Given** a user who has been deactivated, **When** the user attempts to sign in or reuse an existing session, **Then** access is refused and existing sessions for that user are revoked.
8. **Given** a browser that already holds a pre-authentication session, **When** the user signs in, **Then** the session identifier changes so that a previously captured identifier cannot be reused.
9. **Given** a cookie-authenticated state-changing request, **When** the request lacks a valid anti-forgery token, **Then** the request is refused without changing state.

---

### User Story 3 - Apply distinct permissions for ADMIN, OPERATOR and VIEWER (Priority: P1)

An administrator manages accounts and policy; operators use operational capabilities as they are introduced; viewers can read permitted information but change nothing. Every protected action is authorized by the backend, not merely hidden in the interface.

**Why this priority**: The three-role model is a constitutional baseline. Authentication without authorization would expose administration and policy controls to every signed-in user.

**Independent Test**: Seed one user per role, then call the user-management and policy surfaces directly. Confirm that `ADMIN` succeeds, while `OPERATOR` and `VIEWER` are refused and audited.

**Acceptance Scenarios**:

1. **Given** an active `ADMIN`, **When** the administrator opens user management or instance policy, **Then** the administrator can view and change those settings.
2. **Given** an active `OPERATOR`, **When** the operator attempts to create, edit, deactivate or reset another user, or to change instance policy, **Then** the request is refused and the denial is audited.
3. **Given** an active `VIEWER`, **When** the viewer attempts any state-changing action, including user management or policy changes, **Then** the request is refused and the denial is audited.
4. **Given** any signed-in user, **When** the user's role or active status changes, **Then** the new authorization applies to that user's next request without requiring a service restart.
5. **Given** a non-administrator, **When** the user attempts to change their own role, reactivate themselves, or grant themselves another privilege, **Then** the request is refused and audited.
6. **Given** the only active `ADMIN`, **When** that administrator attempts to demote or deactivate themselves, **Then** the change is refused so that the installation always retains at least one active administrator.
7. **Given** a user with insufficient permission, **When** the user requests a protected backend operation directly rather than through the interface, **Then** the backend refuses the request with the same result as an interface attempt.

---

### User Story 4 - Manage users and account lifecycle (Priority: P2)

An administrator creates accounts for colleagues, assigns the appropriate role, corrects account details, issues a replacement temporary password and deactivates accounts that should no longer be used. Accounts are never silently deleted, so audit history remains attributable.

**Why this priority**: M-02 requires multiple users with distinct permissions. A single administrator is sufficient to start, but the product must not require shared accounts.

**Independent Test**: As an administrator, create a user with an `OPERATOR` role, sign in as that user with the one-time password, change the password, then deactivate the account and confirm that sign-in and existing sessions are refused.

**Acceptance Scenarios**:

1. **Given** an administrator, **When** the administrator creates a user with email, display name and role, **Then** the account is created with a one-time temporary password shown once to the administrator and never returned again.
2. **Given** a newly created or reset account, **When** the user first signs in, **Then** the user must choose a new password before reaching any protected function.
3. **Given** an existing email address, **When** an administrator attempts to create another account with the same address in a different letter case or with surrounding whitespace, **Then** the duplicate is rejected.
4. **Given** an existing user, **When** an administrator changes the display name, corrects the email address or changes the role, **Then** the change is applied, audited and reflected in the user's next request; changing the email address revokes the user's existing sessions.
5. **Given** an existing user, **When** an administrator resets the password, **Then** existing sessions are revoked, a new one-time temporary password is shown once, and the user must change it at next sign-in.
6. **Given** an active user, **When** an administrator deactivates the account, **Then** the account can no longer sign in, its sessions are revoked, and the account remains visible for audit purposes.
7. **Given** a deactivated user, **When** an administrator reactivates the account, **Then** the user can sign in again and retains the same identity and audit history.
8. **Given** any user, **When** an administrator attempts to delete the account permanently, **Then** permanent deletion is not offered; deactivation is the supported lifecycle action.
9. **Given** an unauthenticated visitor, **When** the visitor attempts to create an account, **Then** no self-registration or public account-creation path is available.
10. **Given** any user-management action, **When** it succeeds or is refused, **Then** an audit record identifies the acting administrator, the target account and the outcome, without recording passwords or temporary credentials.

---

### User Story 5 - Protect privileged accounts with multi-factor authentication (Priority: P2)

Privileged users enrol a time-based authenticator before gaining access when policy requires it. A password alone is not sufficient for `ADMIN` or `OPERATOR` accounts under the default policy. Enrollment secrets and recovery actions are handled without exposing secret material to logs, audit records or the interface after enrollment.

**Why this priority**: The Constitution requires privileged roles to support MFA and the data model enables it by default. Adding it later would mean retrofitting a security control that the first release is expected to have.

**Independent Test**: With the MFA policy enabled, sign in as an `ADMIN` who has not enrolled MFA, confirm that enrollment is required before any protected function, enrol an authenticator, sign out, and confirm that a valid code is required at the next sign-in.

**Acceptance Scenarios**:

1. **Given** MFA is required for privileged roles and an `ADMIN` or `OPERATOR` has not enrolled, **When** the user signs in, **Then** the user must complete MFA enrolment before reaching any protected function other than enrolment and sign-out.
2. **Given** an MFA enrolment step, **When** the user completes it, **Then** the shared secret is displayed only during enrolment, a valid code is required to activate it, and only an opaque secret reference is retained.
3. **Given** an enrolled privileged user, **When** the user signs in, **Then** a valid time-based code is required after the password and an invalid or expired code produces the same generic failure as a bad password.
4. **Given** MFA is not required by policy, **When** a privileged user signs in without MFA, **Then** access is allowed, the weaker posture is visible to an administrator, and the policy state is auditable.
5. **Given** an administrator, **When** the administrator resets another user's MFA, **Then** the user's sessions are revoked and the user must re-enrol at next sign-in; the reset is audited without recording the old or new secret.
6. **Given** the only active administrator has lost their authenticator, **When** a documented host-level break-glass procedure is used, **Then** the administrator's MFA can be reset without network access, and the action is audited.
7. **Given** any MFA interaction, **When** logs, audit records or error responses are inspected, **Then** no TOTP seed, generated code or recovery material is present.

---

### User Story 6 - Configure instance-wide policy (Priority: P3)

An administrator reviews and adjusts the installation's security and retention policy from secure defaults. Changes are validated, visible and audited, and the high-risk single-operator switch remains off unless an administrator deliberately enables it.

**Why this priority**: M-01 includes configuring the instance. The policy surface is needed to make the secure defaults deliberate and reviewable rather than hidden.

**Independent Test**: As an administrator, change the MFA requirement and the single-operator switch, confirm that defaults were secure before the change, confirm that each change is audited, and confirm that a non-administrator cannot read or change policy.

**Acceptance Scenarios**:

1. **Given** a fresh installation, **When** an administrator views instance policy, **Then** the documented secure defaults are shown, including single-operator mode disabled and MFA required for privileged roles.
2. **Given** an administrator, **When** the administrator changes the MFA requirement, **Then** the change applies to the next sign-in, is audited, and is visible in the policy view.
3. **Given** an administrator, **When** the administrator enables single-operator mode, **Then** the action requires explicit confirmation, the default remains disabled, the installation displays a persistent warning to all authenticated users while the mode is enabled, and the change emits a `POLICY_CHANGED` audit event with severity `HIGH`.
4. **Given** an administrator, **When** the administrator disables single-operator mode, **Then** the warning is removed and the change is audited.
5. **Given** an invalid retention or interval value, **When** an administrator submits the change, **Then** the change is rejected and no setting is partially applied.
6. **Given** an `OPERATOR` or `VIEWER`, **When** the user attempts to read or change the full instance policy, **Then** the request is refused and audited; the single boolean single-operator warning remains available to all authenticated users.
7. **Given** a policy change, **When** the audit record is inspected, **Then** it records the previous and new values in a secret-redacted form.

---

### User Story 7 - Review an immutable, redacted audit trail (Priority: P2)

An administrator can review a chronological record of installation, sign-in activity, refused actions, account changes, MFA changes and policy changes. The record identifies who acted, what happened and the outcome, remains immutable through the application, and never contains credentials or secret material.

**Why this priority**: The Constitution requires an immutable and redacted audit trail for every authentication event, authorization denial, secret access and policy change. Trust in the foundation depends on being able to reconstruct what happened without exposing secrets.

**Independent Test**: Run the installer, then perform a successful sign-in, a failed sign-in, a refused action, a user creation, a role change, an MFA reset and a policy change. Confirm that each appears in the audit trail with the correct actor, target and outcome, that no secret material appears, and that the application offers no way to update or delete a record.

**Acceptance Scenarios**:

1. **Given** a completed installation, **When** an administrator reviews the audit trail, **Then** installation and first-administrator creation are recorded with the system as actor and a correlation identifier.
2. **Given** a successful or failed sign-in, **When** the audit trail is reviewed, **Then** the successful event identifies the authenticated user and the failed event identifies an unauthenticated actor rather than the submitted email address.
3. **Given** a refused action, **When** the audit trail is reviewed, **Then** the denial is recorded with the acting user, the attempted target and a denied outcome.
4. **Given** a user creation, role change, deactivation, MFA reset or policy change, **When** the audit trail is reviewed, **Then** the event identifies the acting administrator, the target and the outcome.
5. **Given** an audit record, **When** any application path attempts to update or delete it, **Then** the attempt is refused.
6. **Given** any audit record or application log, **When** it is inspected, **Then** it contains no password, temporary credential, TOTP seed, session token or other secret supplied during installation; sensitive values are redacted.
7. **Given** a request that triggers several audit events, **When** the records are reviewed, **Then** they share a correlation identifier that allows the sequence to be reconstructed.

---

### Edge Cases

- An unauthenticated visitor reaches the instance before the installer runs. The instance must expose no setup endpoint or default credential and must not be claimable over the network.
- The installer is run by someone who lacks deployment-level access, or its output is captured in shared terminal history or logs. The administrator password must not appear in either place.
- The service crashes or loses its database connection after the administrator details are accepted but before the transaction commits. A retry must be possible and no partial administrator may remain.
- Two operators run the installer at the same time. Exactly one may succeed.
- A password is supplied on the command line instead of at an interactive prompt. The installer must refuse it so it cannot appear in the process list or shell history.
- A user's email address is entered with different letter case or surrounding whitespace. It must match the existing account rather than create a duplicate.
- An administrator deactivates themselves while they are the only active administrator, or demotes the last administrator. The change must be refused.
- A user's role or active state changes while their session is open. The change must apply without waiting for a restart.
- A user is deactivated or their password is reset while a session is active. Existing sessions must stop working.
- A user's authenticator is lost, including the case where the only administrator is affected. A documented, audited break-glass path must remain available.
- The secrets provider is unavailable during MFA enrolment or reset. The operation must fail safely without storing the secret in the application database.
- A reverse proxy terminates TLS. Production cookies must still be marked secure and the application must not fall back to insecure defaults.
- A client submits a state-changing request from another site using an existing session. The request must be refused.
- An expired session is used while a form is being submitted. The request must not apply a partial change.
- Audit retention is configured but the retention-purge procedure is outside this feature. Expired records must not be silently deleted by ordinary application behavior.

## Requirements *(mandatory)*

### Installation and First-Administrator Creation

- **FR-001**: A fresh installation with no users MUST start in an uninitialized state and MUST NOT contain any default, shared, generated-from-source or hardcoded administrator credential.
- **FR-002**: The installation MUST provide an interactive CLI installer that prompts the operator for the initial administrator's email address, display name, password and password confirmation.
- **FR-003**: The installer MUST require deployment-level access, such as a local process, deployment job or authenticated administrative channel. It MUST NOT expose an unauthenticated network setup endpoint.
- **FR-004**: The installer MUST NOT persist the administrator password or other secret input in the application database, command-line arguments, shell history, process list, application logs, error responses or audit records. Passwords MUST be entered through a non-echoing prompt.
- **FR-005**: The installer MUST run only while no administrator exists. After the first administrator is created, every installer attempt MUST be refused and audited.
- **FR-006**: The initial administrator MUST be created as an active `ADMIN` with a normalized email address and an Argon2id password hash. The plaintext password MUST never be stored, logged, returned by an API or written to an audit record.
- **FR-007**: First-administrator creation MUST be atomic and safe under concurrency. A failure or crash MUST leave no partial administrator or partial system policy, and concurrent installer runs MUST result in at most one administrator.
- **FR-008**: Installation MUST initialize the singleton system policy with the documented secure defaults, including single-operator mode disabled and MFA required for privileged roles.
- **FR-009**: Installation MUST create the system-managed self-observation Herd `k9ops-self` with a default production Environment. This feature MUST NOT be required to populate that Herd with Resources or Checks.
- **FR-010**: Installation MUST apply all schema migrations before serving authenticated traffic, and readiness MUST reflect migration completion.
- **FR-011**: A public health or liveness endpoint MUST be available without authentication and MUST expose no user data, secrets, configuration or internal implementation details.
- **FR-012**: Users, system settings and audit history MUST survive process restart, redeployment and supported upgrade without loss.

### Authentication and Sessions

- **FR-013**: Users MUST authenticate with a normalized email address and password. An unknown email address and an incorrect password MUST produce the same generic failure.
- **FR-014**: Password verification MUST use Argon2id. Passwords MUST be between 12 and 128 characters, MUST NOT be empty or whitespace-only, and MUST accept Unicode input.
- **FR-015**: A successful sign-in MUST create a new server-side session and rotate the session identifier. The session token MUST NOT be readable by client-side scripts.
- **FR-016**: Session cookies MUST enforce `HttpOnly`, `SameSite=Strict`, an explicit application path and an expiration. Production cookies MUST additionally be `Secure`; the loopback-only development exception in FR-017 is the only permitted deviation.
- **FR-017**: Production deployments MUST serve authentication and authenticated traffic over HTTPS, with TLS terminated at the deployment edge and HSTS enabled. An insecure-cookie mode MAY exist only for explicitly configured loopback development, MUST bind to a loopback address, and MUST NOT be the default. The application MUST refuse to start with insecure cookies unless the bind address is loopback and the mode is explicitly enabled.
- **FR-018**: Sessions MUST expire after thirty minutes of inactivity and after twelve hours from sign-in, whichever occurs first.
- **FR-019**: Sign-out MUST revoke the server-side session, clear the browser cookie and make replay of the old session token fail.
- **FR-020**: Five consecutive failed sign-in attempts for the same account or source within fifteen minutes MUST trigger a temporary fifteen-minute refusal. The refusal MUST be audited and MUST NOT reveal whether the account exists.
- **FR-021**: Inactive users MUST NOT authenticate, and deactivating a user MUST revoke that user's existing sessions.
- **FR-022**: Unauthenticated interface requests MUST be sent to the sign-in flow. Unauthenticated backend requests MUST be refused without revealing protected data. The unauthenticated authentication surface MUST be limited to sign-in and CSRF-bootstrap. Password-reset initiation is not part of this feature and MAY be introduced only by a later specification. MFA challenge, MFA enrollment verification and password-change verification MUST require the restricted session issued by sign-in and MUST expose no protected data.
- **FR-023**: Authenticated requests with insufficient permission MUST be refused, and the refusal MUST be audited as an authorization denial.
- **FR-024**: Cookie-authenticated state-changing requests MUST be protected against cross-site request forgery.

### Roles and Authorization

- **FR-025**: The system MUST enforce exactly three baseline roles: `ADMIN`, `OPERATOR` and `VIEWER`. Authorization MUST be enforced by the backend for every protected operation, not only by hiding interface controls.
- **FR-026**: `ADMIN` MUST have full control, including user management, role assignment and instance policy.
- **FR-027**: `OPERATOR` MUST be able to use operational capabilities as later features introduce them. In this feature, `OPERATOR` MUST NOT manage users or instance policy.
- **FR-028**: `VIEWER` MUST be read-only. In this feature, `VIEWER` MUST NOT perform any state-changing action, including user management or policy changes.
- **FR-029**: A role or active-status change MUST apply no later than the affected user's next request. Authorization decisions MUST NOT rely on stale cached state.
- **FR-030**: A user MUST NOT change their own role, reactivate themselves, or grant themselves any privilege.
- **FR-031**: The installation MUST always retain at least one active `ADMIN`. The last active administrator MUST NOT be deactivated or demoted.
- **FR-032**: Any authenticated user MUST be able to view their own profile and change their own password after re-authenticating with the current password.

### User Management and Account Lifecycle

- **FR-033**: `ADMIN` MUST be able to list and search users, create accounts, edit display names and email addresses, change roles, reset passwords, and deactivate or reactivate accounts.
- **FR-034**: Email addresses MUST be normalized to lowercase, validated for format and unique case-insensitively across all users.
- **FR-035**: A newly created or reset account MUST receive a single-use temporary password displayed once to the administrator. The user MUST choose a new password before reaching any protected function, and the temporary password MUST NOT be retrievable later.
- **FR-036**: Permanent user deletion MUST NOT be offered. Deactivation MUST preserve the user's identity, role history and audit attribution.
- **FR-037**: Self-registration and public account creation MUST NOT exist.
- **FR-038**: Correcting a user's email address MUST be audited and MUST revoke that user's existing sessions.
- **FR-039**: An administrator MUST NOT set another user's permanent password directly. Password issuance MUST use the one-time temporary-password flow.
- **FR-040**: Every user-management action, successful or refused, MUST produce an audit record that identifies the acting administrator, the target account and the outcome, without recording passwords or temporary credentials.

### Multi-Factor Authentication

- **FR-041**: The system MUST support time-based one-time-password (TOTP) MFA for all users.
- **FR-042**: When policy requires MFA for privileged roles, an `ADMIN` or `OPERATOR` who has not enrolled MUST complete enrolment before reaching any protected function other than enrolment and sign-out.
- **FR-043**: MFA enrolment MUST display the shared secret only during enrolment, require a valid code to activate it, and retain only an opaque secret reference managed by the configured secrets provider.
- **FR-044**: When MFA is required, sign-in MUST require a valid TOTP code after the password. An invalid or expired code MUST produce a generic failure and MUST be audited without recording the code.
- **FR-045**: When MFA is not required, a privileged user MAY sign in without MFA, but the administrator policy view MUST make the weaker posture visible.
- **FR-046**: An `ADMIN` MUST be able to reset another user's MFA. The reset MUST revoke the target user's sessions, require re-enrolment and be audited without recording secret material.
- **FR-047**: A documented host-level break-glass procedure MUST allow recovery when the only active administrator loses their authenticator. The procedure MUST NOT be reachable over the network and MUST be audited.
- **FR-048**: No TOTP seed, generated code, temporary credential or recovery material MUST appear in application logs, audit records, error responses or the application database.

### Instance Policy

- **FR-049**: `ADMIN` MUST be able to view and update the MVP system settings defined by the data model: MFA requirement for privileged roles, single-operator mode, audit retention, check-result retention, finding staleness, finding retention, SBOM staleness, ephemeral-resource retention and the global push-reporting interval.
- **FR-050**: A fresh installation MUST use the documented defaults, including single-operator mode `FALSE`, MFA required for privileged roles `TRUE`, audit retention 365 days, check-result retention 30 days, finding staleness 86400 seconds, finding retention 90 days, SBOM staleness 604800 seconds and ephemeral-resource retention 7 days.
- **FR-051**: `single_operator_mode` MUST default to `FALSE`. Enabling it MUST require explicit confirmation, MUST display a persistent warning while enabled, and MUST emit a `POLICY_CHANGED` audit event with severity `HIGH`. Disabling it MUST also emit a `POLICY_CHANGED` audit event with severity `HIGH`. Any later self-approval under the mode MUST also emit a high-severity audit event. It MUST have no operational effect until a later phase introduces state-changing operations.
- **FR-052**: Invalid or out-of-range policy values MUST be rejected, and no setting may be partially applied.
- **FR-053**: Every policy change MUST be audited with the previous and new values in a secret-redacted form.
- **FR-054**: Only `ADMIN` may read or change the full instance policy. Every authenticated user MAY receive the single boolean flag indicating whether single-operator mode is enabled, solely to display the persistent warning; no other policy value is exposed to non-admins. `OPERATOR` and `VIEWER` MUST be refused and audited when they attempt to read or change the full policy.

### Audit and Security

- **FR-055**: The system MUST maintain an append-only audit trail covering installation and first-administrator creation, successful and failed authentication, authorization denials, session termination, user lifecycle changes, role changes, MFA enrolment and reset, and policy changes.
- **FR-056**: Each audit record MUST include a correlation identifier, the actor when established, the action type, a UTC timestamp, the outcome and the target when identifiable. Installation and system-triggered initialization MUST be attributed to the system, and failed authentication MUST use an unauthenticated actor rather than a submitted email address.
- **FR-057**: Application code MUST NOT expose ordinary update or delete operations on audit records. Retention purging is outside this feature and MUST NOT be simulated by ordinary application behavior.
- **FR-058**: All audit payloads and application logs MUST pass through a centralized secret-redaction filter before persistence or emission.
- **FR-059**: User-facing errors MUST NOT reveal whether an email address exists, internal stack traces, database details, session tokens or secret material.
- **FR-060**: Authenticated browser responses MUST include protections against framing, MIME-type sniffing and caching of sensitive pages.

### Deployment and Operability

- **FR-061**: M-01 MUST support a documented Docker Compose installation path for local development and single-VPS use, and a documented Kubernetes installation path for production use.
- **FR-062**: Both production installation paths MUST use an external database and a configured secrets provider. They MUST NOT embed default database credentials, default administrator credentials or plaintext secrets in images, manifests or source. A separately packaged, explicitly non-production evaluation chart MAY create throwaway PostgreSQL and OpenBao workloads; these remain external services to the application, and the installer never provisions them.
- **FR-063**: The installation MUST expose readiness and liveness information suitable for its deployment platform, and the application MUST not accept authenticated traffic before migrations complete.
- **FR-064**: A supported upgrade MUST preserve users, settings and audit history and MUST use forward-only schema migrations.
- **FR-065**: Installation, first-administrator creation, account recovery (including MFA reset, password reset and lockout clearing) and break-glass procedures MUST be documented so that one technically proficient operator can install, operate and recover the instance.

### Key Entities

- **User**: A human identity with a normalized email address, display name, one of three roles, active status, protected password material and MFA state. A user has a stable identity even when their email address or role changes.
- **Session**: A server-side authenticated session with an issue time, idle and absolute expiry, a revocation state and the owning user.
- **Installation State**: The uninitialized or initialized condition of the instance, derived from the existence of an administrator and the required initial policy and self-observation Herd. Only the interactive installer may move the instance from uninitialized to initialized.
- **Temporary Credential**: A one-time password issued by an administrator for a new or reset account. It is displayed once, must be changed at first use and is never retrievable later.
- **System Policy**: The singleton configuration controlling MFA requirements, single-operator mode and retention windows. It records who changed it and when.
- **Audit Event**: An immutable record of a security-relevant action, including installation, authentication, authorization denial, user lifecycle, MFA and policy events.
- **Role**: The baseline authorization level assigned to a user: `ADMIN`, `OPERATOR` or `VIEWER`.
- **System-Managed Herd**: The built-in `k9ops-self` Herd with a default production Environment, created at installation and reserved for self-observation in a later feature.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A new operator can go from a documented fresh deployment to an authenticated `ADMIN` session in under ten minutes, without editing application code and without using any default or shared credential.
- **SC-002**: In every test, running the installer without deployment-level access, or after an administrator already exists, is refused and creates zero administrators.
- **SC-003**: In every security test, an unauthenticated or insufficiently privileged request is refused; no protected capability is reachable without a valid session and the required role.
- **SC-004**: A role or active-status change affects the user's next request in every test, with no service restart and no stale authorization.
- **SC-005**: A deactivated user and a signed-out user lose access on their next request in every test; replaying a revoked session never succeeds.
- **SC-006**: 100% of installation, authentication, authorization-denial, user-management, MFA and policy events in the test suite produce an audit record, and no audit record can be updated or deleted through the application.
- **SC-007**: Zero plaintext administrator passwords, TOTP seeds, one-time passwords or other secrets supplied during installation appear in the database, logs, audit records, shell history or error responses in the automated security tests.
- **SC-008**: A completed installation retains all users, settings and audit history across a restart and a supported upgrade, with zero data loss.
- **SC-009**: With MFA required, 100% of privileged sign-ins without a valid code are refused; enrolment can be completed by a new administrator in under two minutes.
- **SC-010**: In every test, an installation with one remaining administrator cannot be left without an active administrator through deactivation or demotion.
- **SC-011**: The documented Docker Compose and Kubernetes installation paths both complete successfully from a clean environment using only documented configuration, with zero hardcoded credentials.
- **SC-012**: An administrator can create a second user, assign a role, and have that user sign in and change their temporary password in under three minutes.

## Assumptions

- **Combined delivery:** M-01 and M-02 are delivered as one feature because first-administrator creation is the bridge between them. A later feature may extend either objective without redefining this foundation.
- **Local authentication only:** Email-and-password authentication is the initial method. OIDC, external identity providers, social login and enterprise SSO are out of scope.
- **Interactive CLI installer:** The first administrator is created by an interactive command supplied with the deployment package and run with deployment-level access. It prompts for the administrator's details, works for both Compose and Kubernetes (including a one-off deployment job with a terminal), and exposes no browser-based setup endpoint or bootstrap token.
- **No email delivery:** K9Ops does not send email in this feature. Account creation and password reset use one-time temporary passwords shown once to the administrator. Self-service "forgot password" is out of scope.
- **MFA is included:** The Constitution requires privileged roles to support MFA and the data model defaults MFA to required for `ADMIN` and `OPERATOR`. The first administrator enrols a TOTP authenticator after installation and first-administrator creation, before gaining full access. If the product owner prefers to defer enforcement, the policy default can be changed without changing the role model.
- **Secrets management is available at install:** The installation requires a configured secrets provider (OpenBao or the lightweight local encrypted adapter) for TOTP seeds and future secrets. The application database never stores raw secret material.
- **Both deployment paths are in scope:** Docker Compose is the reference for local development and single-VPS use; Kubernetes manifests or Helm are the production path, as required by the Constitution. A feature slice that implements only one path does not fully satisfy M-01.
- **Optional evaluation bundle:** A separate `k9ops-eval` Helm umbrella chart MAY be provided for a first Kubernetes look. It is explicitly non-production, uses ephemeral OpenBao dev mode, and is never used by the production chart or by `k9ops install`. Operators remain responsible for production PostgreSQL, OpenBao, backups and unseal-key custody.
- **Session timeouts:** Thirty minutes idle and twelve hours absolute are the initial defaults. They may become configurable in a later feature.
- **Single-operator mode has no operational effect yet:** The setting is created, defaulted to off, guarded and audited in this feature, but no state-changing operation exists to self-approve until Phase 2.
- **Self-observation Herd is created, not populated:** The `k9ops-self` Herd and its production Environment exist after installation. Populating it with Resources and Checks belongs to M-20.
- **Audit enum alignment:** The current data model defines audit target types including `USER` and `SYSTEM_POLICY`, but its action enum has no dedicated installation or user-lifecycle action and no severity field. The plan resolves this by extending the action vocabulary and adding a severity field, without weakening append-only auditability.
- **Session and credential state:** The current data model defines users and audit events but no session store, no must-change-password state and no installation state. The plan MUST introduce the minimum forward migrations for these concerns, keep session tokens and temporary credentials out of plaintext storage, and preserve append-only auditability.
- **Retention purge is out of scope:** Settings for retention are configurable, but the separately authorized retention-purge procedure and external SIEM streaming are later work.
- **No notifications, inventory, checks or maintenance:** This feature establishes the foundation only. It does not implement Herds beyond `k9ops-self`, Resources, Relationships, Checks, Findings, notifications or maintenance operations.
- **Operational simplicity:** The installation must remain operable by one technically proficient operator, with documented recovery for a lost administrator credential or authenticator.
- **Accessibility baseline:** The initial interface provides labels, keyboard navigation and visible focus; formal WCAG 2.2 AA certification is out of scope for this feature and accessibility checks are quality work rather than a release gate.
- **Performance targets:** The plan's sign-in p95, authenticated API p95 and concurrency targets are engineering quality goals, not user-facing acceptance criteria in this feature.
- **Operational CLI helper:** `k9ops status` is an optional operator convenience and is not part of the M-01/M-02 acceptance criteria.

## Out of Scope

- Self-registration, public sign-up, invitations and email delivery.
- OIDC, SAML, social login and enterprise identity federation.
- User deletion and anonymization workflows.
- Self-service forgotten-password recovery without an administrator.
- Configurable session timeouts, password policy and lockout thresholds beyond the initial defaults.
- Notification inbox, incident management, alert delivery and per-user read state.
- Inventory, Herds beyond `k9ops-self`, Resources, Relationships, Checks and health assessment.
- State-changing maintenance operations, approvals and single-operator self-approval.
- Audit retention purging, external SIEM streaming and long-term audit export.
- High availability, multi-region replication and distributed deployment orchestration.
- AI-assisted features and any AI provider integration.
