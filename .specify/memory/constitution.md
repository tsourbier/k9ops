# K9Ops Constitution

<!--
Sync Impact Report
==================
Baseline reset: 3.0.0 -> 1.0.0
Rationale: The project owner selected 1.0.0 as the first constitution baseline before implementation. Earlier version labels identify pre-baseline drafts; this reset changes no substantive rules. Future amendments follow the semantic versioning rules below.

Amendment 2.0.0: 1.0.0 -> 2.0.0
Rationale: Constitution II now explicitly permits documented public authentication entry points required to establish or recover a session, and an explicitly enabled, loopback-bound development exception to the `Secure` session-cookie rule. These narrow the scope of two endpoint/cookie MUSTs; every other endpoint and production session remains protected. The amendment is recorded as MAJOR because it adds exceptions to MUSTs.
-->

**Version:** 2.0.0 | **Status:** Active Baseline
**Project:** K9Ops — Infrastructure Guardian
**Tagline:** Operations under control. Observe. Protect. Maintain.
**License:** Apache License 2.0

---

## Preamble

K9Ops is an open-source, self-hosted platform for observing, protecting, and maintaining heterogeneous operational resources, including resources beyond traditional IT infrastructure.

This Constitution is the supreme normative reference for K9Ops. Every specification, plan, task, pull request, test suite, and architectural decision MUST comply with it. Where this Constitution conflicts with any other project document, this Constitution prevails.

### Normative Language

The key words **MUST**, **MUST NOT**, **SHOULD**, **SHOULD NOT**, and **MAY** are interpreted as described in RFC 2119 and RFC 8174.

### Key Definitions

- **Managed Infrastructure**: The operational resources observed or maintained by K9Ops, including, for example, hosts, services, external APIs, certificates, and quotas. Observation does not imply authority to modify a resource.
- **State-Changing Operation**: Any action that modifies managed infrastructure, such as restarting services, altering configuration, installing/updating packages, or changing a resource's access controls. Changes to inventory and lifecycle metadata inside K9Ops are not changes to managed infrastructure.
- **Secret**: Any credential, SSH private key, API token, password, or certificate private key whose exposure could compromise confidentiality or integrity.
- **Single-Operator Mode**: An explicit, opt-in system policy (disabled by default) allowing a single authorized human operator to hold multiple workflow roles (such as requester and approver) while preserving full auditability.

---

## Core Principles

### I. Open Source & Operator Sovereignty (NON-NEGOTIABLE)

- K9Ops MUST be distributed under the **Apache License 2.0**.
- Core functionality MUST be fully self-hosted and MUST NOT depend on proprietary software, paid subscriptions, or mandatory external SaaS platforms.
- All inventory, operational state, credentials metadata, and audit data MUST remain under the deployment owner's control.
- K9Ops MUST be deployable on standard CNCF-conformant Kubernetes-ready infrastructure without cloud-provider lock-in.

### II. Security Before Convenience (NON-NEGOTIABLE)

- Security controls MUST be designed into specifications from the start, never retrofitted.
- Every externally reachable endpoint MUST require authentication and backend-enforced authorization, except:
  - explicitly documented public health/liveness endpoints exposing no sensitive data; and
  - explicitly documented public authentication entry points required to establish or recover a session (sign-in, CSRF-token bootstrap, password-reset initiation) and the restricted-session steps required to complete or recover a session (MFA challenge, MFA enrollment verification, password-change verification for an existing session), which MUST expose no protected data, MUST be rate-limited where applicable, MUST avoid account enumeration, and MUST be enumerated in the feature specification. Restricted-session steps MUST require the limited session issued by sign-in.
- Authentication entry points are not authorization bypasses. Every other endpoint remains protected.
- Fail-closed behavior, least privilege, and secure defaults MUST apply everywhere.
- Passwords MUST be hashed using **Argon2id**. Production session cookies MUST enforce `HttpOnly`, `Secure`, `SameSite=Strict` (or `Lax` where OIDC redirects require it), expiration, and revocation. An explicitly enabled, loopback-bound development profile MAY omit `Secure`; it MUST NOT be used in production.
- Privileged roles (`ADMIN`, `OPERATOR`) MUST support Multi-Factor Authentication (MFA) and SHOULD enforce it by default.
- Secrets MUST NEVER be stored in plaintext in the application database, source repository, container images, logs, error responses, or audit records.
- A concise threat model MUST be authored in `docs/security/` before implementing any new trust boundary, privileged remote executor, or external secrets/identity integration.

### III. Human-Controlled Change & Opt-In Solo Mode (NON-NEGOTIABLE)

- K9Ops MUST strictly separate **read-only observation** from **state-changing operations**.
- Read-only observation, inventory, and health checks MUST be delivered before state-changing maintenance operations are enabled.
- The MVP MUST be read-only with respect to managed infrastructure. State-changing maintenance operations are deferred to a later phase and MUST NOT be exposed by the MVP. Inventory and lifecycle metadata changes inside K9Ops do not constitute changes to managed infrastructure.
- Autonomous production changes MUST NOT be enabled by default.
- By default, state-changing operations MUST enforce separation of duties: the actor requesting an operation MUST NOT be the actor approving it.
- **Single-Operator Mode** (allowing one user to request and approve their own operations) MUST be **disabled by default**, require explicit administrator configuration to enable, display a clear UI/API warning indicator, and emit a high-severity audit event whenever toggled or used for self-approval.
- Every state-changing operation MUST follow an explicit state machine: `REQUESTED -> APPROVED -> EXECUTING -> VERIFYING -> SUCCEEDED`. Execution or verification failure MUST enter `ROLLING_BACK` when a validated rollback plan exists; successful rollback ends in `ROLLED_BACK`, while rollback failure or failure without a rollback plan ends in `FAILED`. `REJECTED` and `CANCELLED` are terminal alternatives before execution.
- Every state-changing operation MUST define target scope, idempotency behavior (where technically possible), execution timeout, and post-execution health verification.

### IV. Least Privilege & Blast-Radius Containment (NON-NEGOTIABLE)

- Remote management MUST NOT require a proprietary K9Ops agent on managed hosts. Standard SSH, Ansible, Prometheus exporters, and log shippers MAY be used.
- Where a threat model justifies it, a narrowly scoped collector or script that pushes observations MAY be preferable to allowing inbound access.
- Installing or modifying collectors/exporters on a managed host is a state-changing operation governed by Principle III and Principle V.
- Remote execution MUST NOT use unrestricted root SSH login; it MUST use dedicated service accounts with narrowly scoped `sudo` rules or command allowlists.
- Arbitrary raw shell execution from user input MUST NOT be permitted; maintenance operations MUST map to typed, parameter-validated, allowlisted actions.
- Infrastructure credentials MUST NOT be readable by users through the UI or API once stored.
- Operational resources MUST maintain canonical, stable internal identifiers independent of mutable hostnames or IP addresses.

### V. Immutable & Redacted Audit Trail (NON-NEGOTIABLE)

- Every authentication event, authorization denial, secret access/rotation, policy change, and state-changing operation MUST generate an append-only audit record.
- Audit records MUST capture correlation ID, actor identity when established, action type, timestamp (UTC), outcome, and the target identity when identifiable. An unknown identity MUST NOT be represented as an authenticated actor.
- When a state-changing operation targets a resource, its audit records MUST identify the canonical resource and link to the request and approval when applicable. Failure records MUST include a secret-redacted diagnostic error summary when available.
- Application code MUST NOT expose `UPDATE` or ordinary `DELETE` operations on audit records. Records MUST remain immutable throughout their configured retention period. Expired records MAY be removed only by a separately authorized, audited retention process.
- All audit payloads and application logs MUST pass through a centralized secret-redaction filter before persistence or emission.

### VI. Modular Monolith & Adapter Boundaries

- The backend MUST be structured as a **modular monolith** with explicit domain boundaries (`domain`, `application`, `adapters`, `web/api`) enforced automatically at build time via **ArchUnit** tests.
- Core domain logic MUST NOT depend on vendor-specific SDKs, HTTP frameworks, or persistence annotations where avoidable, and MUST isolate external systems behind explicit interfaces:
  - `SecretsProvider` (OpenBao as reference adapter; local encrypted/env adapter for lightweight dev/CI)
  - `RemoteExecutor` (SSH / Ansible adapter)
  - `DiscoveryProvider` & `ObservabilityProvider`
- These interfaces do not require automatic discovery or telemetry-backend queries in the MVP. External observability integrations are optional; in the MVP they provide operator-configured references only, without backend credentials, queries, proxying, embedding, or polling.
- Microservices MUST NOT be introduced without a documented Architecture Decision Record (ADR) proving necessity.

### VII. Kubernetes-Native & Reproducible Deployment

- All K9Ops components MUST be deployable declaratively via version-controlled Kubernetes manifests/Helm charts, with a lightweight Docker Compose / single-node setup supported for local development and small-VPS dogfooding.
- Production workloads MUST define explicit CPU/memory requests and limits, non-root security contexts, read-only root filesystems where possible, and liveness/readiness probes.
- Kubernetes Secrets alone MUST NOT be treated as sufficient secrets management; external secrets integration (OpenBao) or SOPS+age encryption MUST be supported.

### VIII. Specification-Driven & Test-Verified Delivery (NON-NEGOTIABLE)

- All features MUST follow the GitHub Spec Kit lifecycle: `Constitution -> Specification -> Clarification -> Plan -> Tasks -> Implementation -> Validation`.
- Every specification MUST define:
  1. Concrete acceptance criteria (including negative/security failure cases).
  2. Explicit state transitions and data contracts.
  3. Required unit, integration (Testcontainers), and security/RBAC tests.
- Implementation MUST NOT introduce behavior that contradicts an approved specification.
- Tests MUST be deterministic, isolated, and MUST NOT connect to live production infrastructure or real credentials.
- Documentation (user docs, API docs, ADRs, threat models) MUST be updated in the same change as the behavior it introduces.

---

## Technical & Security Baseline

### Reference Stack

| Concern | Reference Technology | Notes |
| :--- | :--- | :--- |
| Backend | Java 21+ / Spring Boot | Modular monolith; ArchUnit-enforced boundaries |
| Frontend | Vue.js (TypeScript) | Strict backend-enforced authz; UI hides unauthorized controls |
| Primary Database | PostgreSQL | UUIDv7 primary keys; Flyway versioned migrations |
| Secrets Management | OpenBao | Accessed strictly via `SecretsProvider` port |
| Remote Execution | SSH / Ansible | Scoped accounts, allowlisted actions, command timeouts |
| Observability | Prometheus, Grafana, OpenSearch | Optional reference integrations; K9Ops exposes `/actuator/health` & Prometheus metrics |
| Deployment | Kubernetes (Helm/manifests) + Docker Compose | Single-VPS friendly; no managed-cloud lock-in |
| Config Encryption | SOPS + age | For repository-tracked deployment secrets |
| CI/CD & Spec Tooling | GitHub Actions + GitHub Spec Kit | Automated quality, security, and SBOM gates |

Technology substitutions MUST be recorded in `docs/adr/`.

### Identity, RBAC & Data Protection

- Multi-user authentication and RBAC MUST exist from the initial release (`ADMIN`, `OPERATOR`, `VIEWER` baseline roles).
- Authorization checks MUST be enforced at the application/service boundary and verified by automated negative tests (`403 Forbidden` + audit event).
- Service-to-service and background worker identities MUST be distinct from human accounts and use least-privileged scopes.
- Data retention periods for observations, execution logs, and audit events MUST be configurable.

### Supply Chain & CI/CD Quality Gates

Every pull request and release build MUST execute automated CI checks and fail closed on violations:

1. **Build & Static Analysis:** Compilation, formatting/linting, static bug analysis, and **ArchUnit** architectural boundary tests.
2. **Automated Testing:** Unit tests, PostgreSQL/containerized integration tests (Testcontainers), and RBAC/security regression tests.
3. **Secret Detection:** Automated scanning across commits and workspace files (e.g., Gitleaks).
4. **Dependency & Container Scanning:** SCA vulnerability scanning on Java/Node dependencies and container images (e.g., Trivy/Grype). Critical/High CVEs MUST block release unless covered by a documented, time-bounded exception in `docs/security/exceptions.md`.
5. **Artifact Integrity:** Reproducible container builds pinned to immutable base-image digests, generating a **CycloneDX/SPDX SBOM** and cryptographic image signature (Cosign) on release.

---

## Lightweight Governance & Exceptions

- **Maintainer Workflow:** Contributions are validated against this Constitution via pull request checklists and automated CI gates. When operating as a solo maintainer, PRs MUST still pass all automated CI gates and include a self-review note confirming Constitution compliance and threat-model updates where applicable.
- **Exceptions:** Any temporary deviation from a `MUST` rule MUST be recorded in `docs/security/exceptions.md` with: affected rule, rationale, compensating controls, and an explicit expiration date (max 90 days). Expired exceptions fail CI.
- **Amendments:** Changes to this Constitution require a documented rationale, a semantic version bump (`MAJOR` for removing/weakening a `MUST`, `MINOR` for adding rules, `PATCH` for clarifications), and an updated Sync Impact Report.

---

## Operational Simplicity:

K9Ops MUST favour the simplest architecture that satisfies its security, reliability and functional requirements. Operational complexity introduced by a feature MUST be justified by measurable value. The project MUST remain installable, maintainable and recoverable by a single technically proficient operator. Optional integrations MUST NOT become mandatory dependencies for the core platform.

**Version**: 2.0.0 | **Ratified**: 2026-12-05 | **Last Amended**: 2026-12-10