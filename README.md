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
