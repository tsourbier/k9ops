# ADR 0001: Identity foundation boundaries

**Status**: Accepted
**Date**: 2026-12-10
**Feature**: `specs/001-install-auth-foundation`

## Context

The MVP must install K9Ops without a default credential, authenticate local
users, enforce ADMIN/OPERATOR/VIEWER roles, protect privileged accounts with
TOTP, expose instance policy and keep an immutable, redacted audit trail. The
Constitution requires a modular monolith, backend authorization, Argon2id,
server-side revocation-capable sessions, PostgreSQL as the system of record, a
secrets provider instead of plaintext secrets, and both Compose and Kubernetes
deployment paths.

## Decision

1. **One deployable, layered by package.** The backend is a single Maven module
   with `domain`, `application`, `adapters`, `web` and `cli` packages. ArchUnit
   rejects dependencies from inner to outer layers. There are no microservices.
2. **Interactive CLI bootstrap.** The first administrator is created by
   `k9ops install`, which uses the same application services and database as the
   web application, in one advisory-locked transaction. There is no setup HTTP
   endpoint, no default account and no password argument.
3. **Opaque, server-side sessions.** A 256-bit random token is stored in an
   `HttpOnly`, `Secure`, `SameSite=Strict` cookie; PostgreSQL stores only its
   SHA-256 hash. The session row carries a state machine for forced password
   change and MFA, plus idle and absolute expiry and revocation metadata.
4. **Secrets behind a port.** TOTP seeds and future secrets are stored through
   `SecretsProvider`: OpenBao KV v2 in production, AES-256-GCM with a protected
   key file for development and CI. PostgreSQL stores only an opaque reference.
5. **Append-only audit by database trigger.** Application code has a single
   audit writer with centralized redaction. `UPDATE` is always rejected and
   `DELETE` is rejected for every role except a separately provisioned retention
   role that the application never receives.
6. **Two deployment paths, one image.** Compose covers a workstation or single
   VPS; Helm covers Kubernetes. Both use non-root, read-only root filesystems,
   dropped capabilities, resource limits, probes and edge TLS/HSTS.

## Consequences

- The CLI runs with deployment-level access, so host access is a trust boundary;
  every CLI action is audited and confirmed interactively.
- Role changes and deactivations take effect on the next request because the user
  row is reloaded for every authenticated request.
- The audit trigger makes test cleanup and retention purge explicit operations;
  routine tests use disposable databases per test class.
- Adding an OIDC provider later fits behind the same authentication service and
  session state machine without changing the authorization model.
- The development cookie exception is deliberately narrow: loopback bind plus an
  explicit opt-in, otherwise the process refuses to start.
