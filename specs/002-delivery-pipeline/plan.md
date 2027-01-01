# Implementation Plan: Containerized Delivery Pipeline

**Feature**: 002-delivery-pipeline
**Spec**: [spec.md](spec.md)
**Constitution**: [.specify/memory/constitution.md](../../.specify/memory/constitution.md) v2.0.0

## Technical Context

- **Compose**: Docker Compose v2.24+ (`!override`/`!reset` are already used).
- **Images**: `ghcr.io/tsourbier/k9ops`, one multi-stage image containing the SPA
  and the CLI.
- **CI**: GitHub Actions on `ubuntu-latest`; self-hosted runners are not used
  because the repository is public.
- **Transport**: `tailscale/github-action` creates an ephemeral node in
  `tag:ci`; SSH runs over the tailnet only.
- **Staging TLS**: Caddy `tls internal`, client trust via `caddy trust`.
- **Production TLS**: Caddy with the operator's certificate strategy.
- **Signing**: Cosign keyless (GitHub OIDC).
- **E2E**: Playwright against the dev overlay's published port, after installing
  through a real PTY.

## Constitution Check

| Principle | Impact |
|---|---|
| I. Self-hosted / no lock-in | Images published to GHCR but deployable from any registry; Compose remains the target. |
| II. Security before convenience | No insecure cookies outside dev; secrets stay in host env files/OpenBao; no public SSH. |
| III. Human-controlled operations | Production deploy requires manual approval; rollback is automatic but bounded. |
| V. Auditability | Deployment records the digest and keeps a pre-migration dump. |
| VII. Kubernetes-native & reproducible | Reproducible pinned build, SBOM, signature; Helm gates unchanged. |
| VIII. Specification-driven | This spec/plan/tasks precede implementation. |

No violations. No complexity exceptions.

## Design

### Environments

| Env | Compose files | Project | Edge port | Secrets |
|---|---|---|---|---|
| dev (IDE) | `compose.yaml` + `compose.devcontainer.yaml` | `k9ops-dev` | 5173 (Vite) | local |
| test (CI) | `compose.yaml` + `compose.dev.yaml` | `k9ops-e2e-<run>` | ephemeral -> 8080 | local |
| staging | `compose.yaml` + `compose.openbao.yaml` + `compose.staging.yaml` | `k9ops-stg` | 8443 | OpenBao |
| prod | `compose.yaml` + `compose.openbao.yaml` + `compose.prod.yaml` | `k9ops` | 443/80 | OpenBao |

Overlays set a dedicated bridge subnet so `K9OPS_TRUSTED_PROXIES` can be scoped
to the edge network rather than all Docker bridges.

### Artifact flow

```text
pull_request  -> verify only
push main     -> build once -> scan -> SBOM -> sign -> push sha-<sha>
              -> E2E on the digest -> deploy staging (auto)
push v*       -> reuse published digest -> approval -> deploy prod
```

The publish workflow exposes the resolved digest as an output. Deploy workflows
never rebuild.

### Deploy contract

`deploy/scripts/deploy.sh <image@digest>` runs on the host:

1. read `K9OPS_ENVIRONMENT`, `COMPOSE_PROJECT_NAME` and `K9OPS_DB_*` from
   `/etc/k9ops/<env>.env`;
2. `pg_dump` to `/var/backups/k9ops`;
3. `docker compose pull` and `up -d --wait`;
4. probe readiness through the edge;
5. on failure, re-`up` the previous digest from `.current-digest` and exit 1.

The script is idempotent and safe to re-run.

### E2E installation

`k9ops install` requires `System.console()`, so CI allocates a PTY with
`script(1)` and feeds the four prompt answers. No non-interactive installer path
is added; the production trust boundary is unchanged.

## Project Structure (changes)

```text
.github/workflows/ci.yml              # verify gates only
.github/workflows/publish.yml         # build, sign, publish, E2E
.github/workflows/deploy.yml          # reusable Tailscale SSH deploy
.github/workflows/deploy-staging.yml  # on main
.github/workflows/deploy-prod.yml     # on tag, environment: production
.github/dependabot.yml
.devcontainer/devcontainer.json
deploy/compose/compose.yaml           # parameterized project name
deploy/compose/compose.devcontainer.yaml
deploy/compose/compose.staging.yaml
deploy/compose/compose.prod.yaml
deploy/compose/Caddyfile.staging
deploy/compose/Caddyfile.prod
deploy/compose/env/staging.env.example
deploy/compose/env/prod.env.example
deploy/scripts/deploy.sh
deploy/scripts/e2e-install.sh
docs/operations/release.md
```

## Risks and Mitigations

| Risk | Mitigation |
|---|---|
| Staging and prod share a Docker network/volume | Explicit project names and per-environment subnets; `docker compose config` gate. |
| Deploy restarts a sealed OpenBao | Document manual unseal; deploy does not recreate `openbao` unless its config changed. |
| Digest drift between staging and prod | Production input is the digest output of the publish workflow, not a tag. |
| MFA blocks automated sign-in | E2E handles enrollment in-browser with a generated TOTP code. |
| Flyway prevents rollback | Expand/contract rule documented in the release runbook. |
| Public repo + self-hosted runner | No self-hosted runners; SSH over Tailscale. |
