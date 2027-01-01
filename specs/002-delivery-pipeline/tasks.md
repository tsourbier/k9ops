# Tasks: Containerized Delivery Pipeline

**Feature**: 002-delivery-pipeline
**Plan**: [plan.md](plan.md)
**Spec**: [spec.md](spec.md)

## Phase 1 — Environment model

- [ ] T001 Parameterize the Compose project name in `deploy/compose/compose.yaml`.
- [ ] T002 Add `deploy/compose/compose.staging.yaml` with a dedicated subnet, OpenBao wiring, no published app port and a Caddy edge on 8443.
- [ ] T003 Add `deploy/compose/compose.prod.yaml` with a dedicated subnet, OpenBao wiring, no published app port and a Caddy edge on 443/80.
- [ ] T004 Add `Caddyfile.staging` (internal CA) and `Caddyfile.prod` (operator certificate) with HSTS.
- [ ] T005 Add `env/staging.env.example` and `env/prod.env.example`; never commit real values.

## Phase 2 — Containerized development

- [ ] T006 Add `deploy/compose/compose.devcontainer.yaml` (workspace, PostgreSQL, loopback bridge) and `.devcontainer/devcontainer.json`.
- [ ] T007 Make the Vite proxy target configurable via `VITE_API_TARGET` while keeping the current default.
- [ ] T008 Document the devcontainer workflow and the loopback-cookie constraint.

## Phase 3 — CI

- [ ] T009 Reduce `ci.yml` to pull-request verification and add `docker compose config` validation for every overlay.
- [ ] T010 Add `publish.yml`: build once, Trivy, SBOM, Cosign, push `sha-<sha>` and semver tags, expose the digest.
- [ ] T011 Add an E2E job that installs through a PTY, runs Playwright against the published digest and uploads traces.
- [ ] T012 Add `.github/dependabot.yml` for Maven, npm, Docker and GitHub Actions.
- [ ] T013 Pin third-party actions by commit SHA.

## Phase 4 — Deployment

- [ ] T014 Add `deploy/scripts/deploy.sh` with backup, health gate and rollback.
- [ ] T015 Add `deploy/scripts/e2e-install.sh` using `script(1)` to allocate a PTY.
- [ ] T016 Add the reusable `deploy.yml` workflow using Tailscale SSH.
- [ ] T017 Add `deploy-staging.yml` (push `main`) and `deploy-prod.yml` (tag, `production` environment).
- [ ] T018 Add post-deploy smoke tests through the edge.

## Phase 5 — Documentation and validation

- [ ] T019 Write `docs/operations/release.md` (prerequisites, promotion, rollback, backups, OpenBao unseal).
- [ ] T020 Update `docs/operations/install.md` and `README.md` to reference the environments and pipeline.
- [ ] T021 Validate: `docker compose config` for every overlay, frontend lint/test/build, shell syntax checks.

## Dependencies

- Phase 1 blocks Phases 2–4.
- Phase 3 blocks Phase 4.
- Phase 5 follows Phase 4.
