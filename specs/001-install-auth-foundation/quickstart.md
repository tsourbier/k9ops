# Quickstart Validation: Install, Bootstrap and User Authentication

**Feature**: [spec.md](spec.md)
**Plan**: [plan.md](plan.md)
**Contracts**: [OpenAPI](contracts/openapi.yaml), [CLI](contracts/cli.md)
**Data model**: [data-model.md](data-model.md)

This guide validates the feature end to end. It is a run guide, not an implementation guide. Commands assume the repository root and a local checkout.

## 1. Prerequisites

| Tool | Version |
|---|---|
| Java | 21 LTS |
| Maven | Wrapper supplied with the repository |
| Node.js | 20 LTS or newer |
| Docker | Current stable with Compose v2 |
| kubectl / Helm | Optional, for the Kubernetes path |
| Authenticator app | Any TOTP client, for the MFA scenarios |

The quickstart uses the development Compose overlay and the local encrypted secrets adapter. Production must use OpenBao or an equivalent external secrets provider.

## 2. Local Compose installation

### 2.1 Prepare configuration

```bash
cp deploy/compose/.env.example deploy/compose/.env
mkdir -p deploy/compose/secrets
openssl rand -out deploy/compose/secrets/local.key 32
chmod 600 deploy/compose/secrets/local.key
```

Set the database password and other non-secret values in `deploy/compose/.env`. Do not commit `.env` or the key file.

The development overlay binds the application to `127.0.0.1` and explicitly enables insecure cookies only for that loopback address. The application refuses to start with insecure cookies on a non-loopback bind. For any other host, use HTTPS and the production profile.

### 2.2 Start PostgreSQL and complete installation

```bash
docker compose \
  -f deploy/compose/compose.yaml \
  -f deploy/compose/compose.dev.yaml \
  up -d postgres

docker compose \
  -f deploy/compose/compose.yaml \
  -f deploy/compose/compose.dev.yaml \
  run --rm k9ops-cli install
```

The installer prompts for the administrator email, display name, password and confirmation. The password prompt must not echo.

Expected result:

```text
K9Ops installation completed.
Administrator: <your-email>
The web interface is ready. Sign in with the password you entered.
```

### 2.3 Start the application

```bash
docker compose \
  -f deploy/compose/compose.yaml \
  -f deploy/compose/compose.dev.yaml \
  up -d k9ops-web
```

Open `http://localhost:8080` and sign in. With the default policy, the first sign-in must be completed by enrolling a TOTP authenticator before any other protected function is available.

### 2.4 Re-run the installer

```bash
docker compose \
  -f deploy/compose/compose.yaml \
  -f deploy/compose/compose.dev.yaml \
  run --rm k9ops-cli install
```

Expected result: the command refuses because the installation is complete, exits with code `2`, and writes an `INSTALL_REFUSED` audit event.

## 3. Production Compose path

The production-oriented Compose file uses PostgreSQL and OpenBao with persistent storage. The documented steps must cover:

1. Initializing and unsealing OpenBao for the first time.
2. Creating a least-privilege KV v2 token for K9Ops.
3. Setting database and OpenBao connection values outside the repository.
4. Terminating TLS at a reverse proxy or documented external edge, enabling HSTS, and confirming the session cookie is `Secure`.
5. Running `k9ops install` as a one-off container.
6. Starting the web container and confirming readiness.

The full operator procedure belongs in `docs/operations/install.md`. It must never print a secret or place one in a Compose file committed to the repository.

## 4. Kubernetes path

Install the chart with externally managed PostgreSQL and OpenBao, and enable a TLS Ingress with HSTS for production:

```bash
helm upgrade --install k9ops deploy/helm/k9ops \
  --namespace k9ops \
  --create-namespace \
  -f deploy/helm/k9ops/values.yaml \
  --set ingress.enabled=true \
  --set ingress.tls.enabled=true
```

The chart must reference external PostgreSQL and OpenBao Secrets (`k9ops-db`, `k9ops-openbao`); Kubernetes Secrets alone are not the secrets-management strategy. Confirm the Ingress serves HTTPS and the session cookie is `Secure`.

Run the installer as a one-off interactive Pod, not as a Helm hook. The Pod manifest references the application ConfigMap and the database and OpenBao Secrets:

```bash
kubectl apply -f deploy/kubernetes/installer-pod.yaml
kubectl attach -it -n k9ops pod/k9ops-install
kubectl delete pod -n k9ops k9ops-install
```

Then expose the service locally:

```bash
kubectl port-forward --namespace k9ops service/k9ops-web 8080:8080
```

Expected result: the same bootstrap, sign-in and MFA journey as the Compose path.

### 4.1 Evaluation-only Kubernetes bundle

The separate `deploy/helm/k9ops-eval` chart exists for a first look on a bare
cluster. It bundles throwaway PostgreSQL and an ephemeral OpenBao dev server,
and is explicitly not a production path.

```bash
TOKEN=$(openssl rand -hex 24)
helm dependency build deploy/helm/k9ops-eval
helm upgrade --install k9ops-eval deploy/helm/k9ops-eval \
  --namespace k9ops-eval --create-namespace \
  --set k9opsEval.openbaoToken="$TOKEN" \
  --set openbao.server.dev.devRootToken="$TOKEN"
kubectl -n k9ops-eval port-forward svc/k9ops-eval 8443:80
```

Open `https://localhost:8443`, accept the self-signed certificate and run the
installer from the application pod as described in §4.4 of the install runbook.
Restarting OpenBao loses its data by design; use the production chart for
anything that must persist.

## 5. End-to-end validation scenarios

### 5.1 Installation is secure and one-time

1. Start with an empty database.
2. Confirm there is no default login and no browser setup page.
3. Run `k9ops install` with a valid email, display name and password.
4. Confirm the administrator can sign in.
5. Re-run the installer and confirm exit code `2`, no second administrator and an `INSTALL_REFUSED` audit event.
6. Restart PostgreSQL and the application; confirm the administrator, policy, `k9ops-self` Herd, production Environment and audit history persist.
7. Apply the next migration version over the existing installation; confirm users, settings, the `k9ops-self` Herd and audit history remain intact.

### 5.2 Authentication and session security

1. Sign in with the correct password. In the loopback development profile, confirm the session cookie is `HttpOnly` and `SameSite=Strict`; confirm `Secure` on the HTTPS production path.
2. Sign out. Replaying the old cookie must fail.
3. Attempt an unknown email and a wrong password. Both must return the same generic failure and produce `AUTH_FAILED` audit events with an `UNAUTHENTICATED` actor.
4. Submit five bad passwords for one account. Confirm a fifteen-minute refusal and a `429` response.
5. Use a valid session after the idle or absolute timeout. Confirm re-authentication is required.
6. Change a user's role while their session is open. Confirm the new role applies on the next request.

### 5.3 Authorization

1. Create one `OPERATOR` and one `VIEWER` through the admin UI or API.
2. As `OPERATOR`, attempt to call `POST /api/v1/admin/users` and `PUT /api/v1/admin/settings`. Both must return `403` and produce `AUTHZ_DENIED`.
3. As `VIEWER`, attempt any mutation. It must return `403` and be audited.
4. As `ADMIN`, request the same endpoints. They must succeed.
5. Attempt to demote or deactivate the only active administrator. The request must be refused with a domain conflict and an audit event.

### 5.4 User lifecycle

1. As `ADMIN`, create a user with the `OPERATOR` role.
2. Copy the one-time temporary password. Confirm it is not shown again.
3. Sign in as the new user. Confirm the password-change screen appears before any protected function.
4. Change the password. Confirm the new password works and the temporary password does not.
5. Reset the password as an administrator. Confirm existing sessions are revoked and a new temporary password is required.
6. Deactivate the user. Confirm sign-in and existing sessions fail.
7. Reactivate the user. Confirm the same identity and audit history remain.

### 5.5 MFA

1. With `mfa_required_for_privileged_roles = TRUE`, sign in as an `ADMIN` without MFA. Confirm the session is restricted to MFA enrollment.
2. Complete enrollment with an authenticator. Confirm the shared secret is shown once.
3. Sign out and sign in again. Confirm a valid TOTP code is required.
4. Submit an invalid code. Confirm the generic failure and `AUTH_FAILED` audit event.
5. As an administrator, reset another user's MFA. Confirm sessions are revoked and the user must re-enroll.
6. For the only administrator, run the documented break-glass command:

   ```bash
   docker compose -f deploy/compose/compose.yaml -f deploy/compose/compose.dev.yaml \
     run --rm k9ops-cli admin reset-mfa --email admin@example.com
   ```

   Confirm the action is audited with actor `SYSTEM` and `details_json.channel = "cli"`.

### 5.6 Policy

1. As `ADMIN`, open the policy page. Confirm the defaults: single-operator mode disabled, MFA required for privileged roles.
2. Change a retention value. Confirm it is saved, audited and visible after reload.
3. Enable single-operator mode without the confirmation string. Confirm `422`.
4. Enable it with `ENABLE SINGLE-OPERATOR MODE`. Confirm the persistent warning appears to all authenticated users and a `POLICY_CHANGED` event with severity `HIGH` is recorded.
5. Disable it. Confirm the warning disappears and the change is audited with severity `HIGH`.
6. Submit an out-of-range retention value. Confirm it is rejected atomically.

### 5.7 Audit trail

1. Perform installation, a successful sign-in, a failed sign-in, a refused admin action, a user creation, a role change, an MFA reset and a policy change.
2. Open the audit view. Confirm every event has an actor, action, severity, UTC time, outcome, target and correlation ID.
3. Confirm failed authentication is attributed to `UNAUTHENTICATED`, not to the submitted email.
4. Confirm no password, temporary password, TOTP seed, session token or secret reference appears in any audit record or log.
5. Attempt to update or delete an audit event through the application. No such operation may exist.
6. Confirm a multi-event request shares a correlation ID.

### 5.8 Health and readiness

```bash
curl -i http://localhost:8080/actuator/health/liveness
curl -i http://localhost:8080/actuator/health/readiness
```

Expected result: both return `200` when the process, database, Flyway migration state and secrets provider are healthy; readiness returns `503` when a dependency is unavailable; neither response reveals users, secrets or configuration.

### 5.9 Timing checks

Record elapsed time for the three time-based success criteria. Run each scenario on the documented Compose and Kubernetes paths.

| Success criterion | Start | End | Budget |
|---|---|---|---|
| SC-001 | First documented deployment command | Authenticated `ADMIN` session | Under 10 minutes |
| SC-009 | Opening MFA enrollment as a new administrator | Successful enrollment and sign-in | Under 2 minutes |
| SC-012 | Opening user creation | Second user signs in and changes the temporary password | Under 3 minutes |

Record the measurements in this file or the PR that validates the feature.

## 6. Automated validation

Run the deterministic suites before considering the feature complete:

```bash
# Backend compile, unit, architecture and integration tests
./mvnw -q verify

# Explicit Testcontainers integration profile
./mvnw -q -Pit verify

# Front end
cd frontend
npm ci
npm run lint
npm test
npm run build
npm run test:e2e

# Deployment and supply-chain checks
cd ..
gitleaks detect --source .
trivy fs .
helm lint deploy/helm/k9ops
docker compose -f deploy/compose/compose.yaml -f deploy/compose/compose.dev.yaml config --quiet
```

Expected result: every command exits `0`; no test connects to a live production host or uses a real credential.

## 7. Negative and recovery checks

| Check | Expected result |
|---|---|
| Installer run without a TTY | Exit code `5`; no administrator created. |
| Installer run with a password argument | Refused; no administrator created. |
| Installer run with a database or secrets provider down | Exit code `4`; transaction rolled back. |
| Two installers run concurrently | Exactly one succeeds; the other is refused. |
| Duplicate email in different case | Rejected with a conflict. |
| CSRF header missing on a mutation | `403`; no state change. |
| Revoked or expired session | `401`; no protected data. |
| Non-admin calls an admin endpoint | `403` and `AUTHZ_DENIED`. |
| Last admin demotion or deactivation | Refused and audited. |
| Invalid TOTP code | Generic failure and `AUTH_FAILED`. |
| Secrets provider unavailable during MFA enrollment | Safe failure; no secret stored in PostgreSQL. |
| Only administrator loses password or MFA | CLI `admin reset-password`, `admin reset-mfa` and `admin unlock` work, revoke sessions where applicable, and are audited with actor `SYSTEM`. |
| Production HTTPS / Secure cookie | The production profile serves HTTPS through the edge, sends HSTS, and sets the session cookie `Secure`. |
| Insecure-cookie mode on a non-loopback bind | The application refuses to start. |
| Session housekeeping | Expired/revoked `user_sessions` older than 30 days are removed without affecting active sessions. |
| Upgrade preservation | Users, settings, `k9ops-self`, environments and audit history survive the upgrade. |
| Production Compose app hardening | `docker inspect` shows a non-root user, read-only root filesystem, CPU/memory limits and a healthy liveness check. |
| Audit update or delete | No application path exists; database trigger rejects direct mutation. |

## 8. Troubleshooting

| Symptom | Check |
|---|---|
| `Interactive terminal required` | Run the installer with `docker compose run` or `kubectl run -it`; do not pipe input. |
| Installer exits `2` | An installation already exists. Use the recovery commands instead of reinstalling. |
| Readiness stays `503` | Check PostgreSQL, Flyway history and OpenBao seal/health. |
| Sign-in works but every action is forbidden | Check the user's role and active status; role changes apply on the next request. |
| MFA enrollment fails | Check the secrets provider token scope and reachability. |
| Cookie rejected over HTTP | Use the explicit loopback development profile; production requires HTTPS. |
| Application refuses to start with insecure cookies | Bind to `127.0.0.1` for the loopback development profile, or use HTTPS with `Secure` cookies for any other host. |
| Locked out of the only admin | Use the documented host-level `k9ops admin reset-mfa` or `reset-password` recovery path. |

## 9. Validation record

Recorded on 2026-12-10 in the implementation environment.

### 9.1 Automated suites

| Check | Command | Result |
|---|---|---|
| Backend unit, architecture and Testcontainers suites | `cd backend && ./mvnw -B verify` | Pass: 33 surefire tests and 45 failsafe tests, 0 failures. |
| Front-end unit tests | `cd frontend && npm test` | Pass: 7 files, 11 tests. |
| Front-end lint | `cd frontend && npm run lint` | Pass: 0 errors. |
| Front-end production build | `cd frontend && npm run build` | Pass: `vue-tsc` and Vite build succeeded. |
| OpenAPI contract | `npx @redocly/cli lint contracts/openapi.yaml` | Valid; 3 non-blocking warnings for missing `4XX` on public health probes. |
| Helm | `helm lint deploy/helm/k9ops` and `helm template ...` | Lint passes; renders ServiceAccount, ConfigMap, Service, Deployment and optional TLS Ingress. |

### 9.2 Docker Compose journey (development overlay)

The image used the multi-stage `Dockerfile` and the `compose.yaml` +
`compose.dev.yaml` overlay. The installer was driven through a real TTY.

| Scenario | Observed result |
|---|---|
| Installer creates the first administrator | Exit `0`; administrator, policy, `k9ops-self` Herd, `production` Environment and `INSTALL_COMPLETED` created. |
| Second installer run | Exit `2` before prompting; `INSTALL_REFUSED` written with actor `SYSTEM` and outcome `DENIED`. |
| Readiness | `{"status":"UP"}` with database, Flyway V4 and the local secrets provider healthy. |
| SPA delivery | `/` returns the built `index.html`. |
| Sign-in with MFA required | `202` and `MFA_ENROLLMENT_REQUIRED`; the restricted cookie is `HttpOnly`, `SameSite=Strict`, five-minute expiry. |
| MFA enrollment | Valid TOTP code returns `200 ACTIVE`, rotates the session token and writes `MFA_ENROLLED` and `SECRET_ACCESSED`. |
| Restart and upgrade preservation | Recreating the app container leaves the schema at V4 and preserves 1 user, 1 policy row, the `k9ops-self` Herd, its environment and the audit history. |
| MFA challenge after restart | `202 MFA_CHALLENGE_REQUIRED`, then `200 ACTIVE` with a valid code. |
| Logout | `204`; replaying the old cookie returns `401`. |
| Container hardening | `docker inspect` shows `user=10001:10001`, `read_only=true` and `cap_drop=[ALL]`. |
| Loopback cookie guard | Starting the development profile with `SERVER_ADDRESS=0.0.0.0` exits with `Refusing to start: insecure cookies are only permitted when server.address is loopback`. |
| Timing | The install container completed in a few seconds after startup; sign-in, enrollment and user creation each completed in well under one second of request time. All are far below the SC-001 (10 min), SC-009 (2 min) and SC-012 (3 min) human-scale budgets. |

The production overlay was config-validated (`docker compose ... config`). A live
TLS edge and OpenBao were not available here; the `Secure` cookie attribute is
covered by `SessionCookieFactoryTest`, and HSTS on secure requests is covered by
`CsrfSecurityIT`.

### 9.3 Kubernetes

The production chart is linted and rendered. The live production Kubernetes
quickstart (§4) was **not** executed because no cluster with external
PostgreSQL/OpenBao was available in this environment.

The evaluation bundle was validated on a local `kind` cluster:

| Scenario | Observed result |
|---|---|
| Dependency build, lint and render | `helm dependency build`, `helm lint` and `helm template` pass. |
| Bundle rollout | PostgreSQL, OpenBao dev server and the application (with TLS sidecar) reached Ready. |
| HTTPS edge | The self-signed sidecar served the SPA and readiness over HTTPS and sent HSTS. |
| Installer | The CLI inside the application pod created the first administrator. |
| Secure cookies | The session cookie carried `Secure`, `HttpOnly` and `SameSite=Strict`. |
| MFA with OpenBao | Enrollment returned a secret, stored only an `openbao://...` reference in PostgreSQL, and a valid code activated the session. |
| PostgreSQL restart | Users, policy, audit history and the MFA reference survived; sign-in returned to `MFA_CHALLENGE_REQUIRED`. |

OpenBao dev mode intentionally loses its data on restart; the bundle is not a
production path. Run the production §4 quickstart before a production release.
