# Feature Specification: Containerized Delivery Pipeline

**Feature**: 002-delivery-pipeline
**Status**: Draft
**Owner**: Maintainer
**Depends on**: [001-install-auth-foundation](../001-install-auth-foundation/spec.md)

## Problem

The application image is production-grade, but the delivery path around it is not:
development runs on the host against containerized dependencies, staging does not
exist, and CI builds an image that is never published, signed or deployed. There
is no automated end-to-end gate and no reproducible path from `main` to a host.

This feature adds environments and a pipeline. It changes no application
behaviour, domain rule, API contract or database schema.

## Scope

- A fully containerized development environment with hot reload.
- Separate `dev`, `test`, `staging` and `prod` environments with non-colliding
  ports, networks, volumes and configuration.
- Staging and production use the production profile, TLS at the edge, OpenBao and
  secure cookies. Development is the only environment permitted to use insecure
  cookies.
- CI builds the image once per commit, scans it, generates an SBOM, signs it and
  publishes it to GHCR under an immutable digest.
- Staging deploys automatically from `main`; production deploys only from a
  version tag, behind a manual approval environment, by digest.
- Deployments are health-gated and roll back to the previous digest when the
  readiness probe fails.
- A release runbook documents prerequisites, promotion, rollback and backups.

## Out of Scope

- Kubernetes changes. The Helm chart is still validated, but this feature does
  not deploy to Kubernetes.
- Public DNS or a public ingress for staging.
- Automatic OpenBao unseal. Unsealing remains a manual operator action.
- Blue/green or multi-node orchestration. One host per environment is enough.

## User Stories

### US1 — Containerized development (P1)

A maintainer opens the repository in a container and gets Java 21, Node 22, Maven
and PostgreSQL without installing them on the host. Vite hot reload proxies
`/api` to the backend inside the same container network namespace.

**Acceptance**: `devcontainer up` succeeds from a clean checkout; `http://localhost:5173`
serves the SPA; a source edit reloads the page; the backend binds loopback only
and sign-in works with the development profile.

### US2 — Reproducible artifacts (P1)

Every push to `main` produces exactly one image, identified by the commit SHA.

**Acceptance**: GHCR contains `sha-<commit>`; the digest is signed, has an SBOM and
provenance; the E2E suite runs against that digest.

### US3 — Staging promotion (P1)

A merge to `main` deploys the tested digest to staging on the maintainer's
machine and verifies readiness over TLS.

**Acceptance**: `https://k9ops.localhost:8443` serves the build; the readiness probe
passes through Caddy; the staging stack uses separate volumes from production.

### US4 — Production release (P1)

A version tag deploys the digest already validated in staging, after approval.

**Acceptance**: the workflow requires the `production` environment; the host
records the deployed digest; a failed readiness probe restores the previous
digest and the job fails; a pre-deploy database dump exists.

### US5 — Coexistence (P2)

Development, staging and production can run on the same machine without
collisions.

**Acceptance**: distinct Compose project names, host ports, networks and volumes;
`docker compose config` validates every overlay.

## Functional Requirements

- **FR-001** Compose project names MUST be overridable; no file may pin a single
  project name.
- **FR-002** Only the edge proxy publishes a host port in staging and production.
- **FR-003** Staging and production MUST use `K9OPS_SECRETS_PROVIDER=openbao` and
  MUST NOT enable insecure cookies.
- **FR-004** The image MUST be built once per commit and promoted by digest.
- **FR-005** Release images MUST be scanned, SBOM-attested and signed before
  deployment.
- **FR-006** Production deployment MUST require a protected GitHub Environment
  and a version tag.
- **FR-007** A failed readiness check MUST restore the previously deployed digest.
- **FR-008** A database dump MUST be written before migrations run.
- **FR-009** Deployment transport MUST NOT expose SSH to the public internet.
- **FR-010** The end-to-end suite MUST run against the published digest.

## Non-Functional Requirements

- CI pull-request feedback under 15 minutes.
- No secret is stored in the repository, in an image, or in a workflow file.
- Deployment is idempotent; re-running it with the same digest is a no-op.
- Rollback requires forward-compatible (expand/contract) Flyway migrations.

## Security Considerations

- GHCR access on hosts uses a read-only package token stored outside the
  repository.
- GitHub Actions are pinned by commit SHA.
- Tailscale ACLs restrict the CI tag to port 22 on the two deployment hosts.
- The deploy user is not the root user; Docker group access is treated as
  root-equivalent and documented.
- No workflow triggered by `pull_request` runs on a self-hosted runner.

## Success Criteria

- **SC-001** A clean checkout reaches a working dev UI in under 10 minutes.
- **SC-002** Every `main` commit maps to exactly one signed image digest.
- **SC-003** Staging and production never share a volume, network or database.
- **SC-004** A deliberately broken image is rolled back automatically and the
  workflow fails.
- **SC-005** The release runbook lets an operator reproduce a deployment from
  scratch.

## Assumptions

- Staging runs on the maintainer's macOS machine with Docker Desktop.
- Production runs on a single Debian host with Docker Engine and Compose v2.
- Both hosts join the same Tailscale tailnet.
- Staging TLS uses Caddy's internal CA (`caddy trust` once per client).
- The `production` GitHub Environment already exists with required reviewers.

## Open Questions

None blocking. Public exposure of production TLS (Caddy vs. an external edge) is
deployment-specific and remains documented in the runbook.
