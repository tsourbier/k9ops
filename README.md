# K9Ops

**Operations under control. Observe. Protect. Maintain.**

K9Ops is an open-source, self-hosted platform for infrastructure
observability, security monitoring and controlled maintenance.

Early-stage project — specifications and architecture are under development.

## Identity foundation (M-01 + M-02)

The first implemented vertical slice covers installation, authentication, user
administration, role-based authorization, TOTP MFA, instance policy and an
immutable audit trail.

- Runbook: [docs/operations/install.md](docs/operations/install.md)
- Recovery: [docs/operations/recovery.md](docs/operations/recovery.md)
- Threat model: [docs/security/threat-model-auth.md](docs/security/threat-model-auth.md)
- Architecture decision: [docs/adr/0001-identity-foundation.md](docs/adr/0001-identity-foundation.md)
- Evaluation bundle: [deploy/helm/k9ops-eval/README.md](deploy/helm/k9ops-eval/README.md) (non-production)
- Specification and plan: [specs/001-install-auth-foundation](specs/001-install-auth-foundation/plan.md)

## Delivery pipeline (M-03)

Staging and production are deployed from CI, never from a laptop: every image is
built once, scanned, signed, pushed by digest, smoke-tested through the real
installer, and only then rolled out over Tailscale SSH with an automatic
rollback when the health gate fails.

| Workflow | Trigger | What it does |
| --- | --- | --- |
| [ci.yml](.github/workflows/ci.yml) | pull request | backend, frontend, Helm and compose-overlay validation, secret scan, Trivy |
| [publish.yml](.github/workflows/publish.yml) | push to `main`, `v*` tag | build → scan → SBOM → Cosign sign → E2E → deploy staging or production |
| [deploy.yml](.github/workflows/deploy.yml) | reusable | Tailscale SSH rollout to `/opt/k9ops` and health gate |

- Release runbook: [docs/operations/release.md](docs/operations/release.md)
- Delivery specification: [specs/002-delivery-pipeline](specs/002-delivery-pipeline/plan.md)
- Fully containerized development: open the repository in the bundled
  [.devcontainer](.devcontainer/devcontainer.json); PostgreSQL runs beside it and
  nothing is installed on the host. See
  [docs/operations/install.md § 2.0](docs/operations/install.md).

Quick local validation:

```bash
cd backend
./mvnw -B verify

cd ../frontend
npm ci
npm run lint
npm test
npm run build
```
