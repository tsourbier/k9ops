# K9Ops Installation Runbook

This runbook installs the identity foundation: the web application, PostgreSQL,
the configured secrets provider and the interactive installer that creates the
first administrator. No default credential exists, and there is no browser
setup endpoint.

The pipeline that builds, signs and deploys the image to staging and production is
documented separately in [release.md](release.md). This runbook covers the
manual and Kubernetes paths.

## 1. Prerequisites

| Component | Minimum |
|---|---|
| Docker Engine / Docker Desktop | 24 with Compose v2 |
| Kubernetes (production) | 1.28 with an Ingress controller |
| Helm | 3.14 |
| PostgreSQL | 16 |
| OpenBao (production) | 2.x, KV v2 enabled |
| TLS | Certificate for the public hostname, terminated at the edge |

The deployment needs a database role that owns the `k9ops` schema but is **not**
a superuser and is **not** the audit-retention role. The retention role is
provisioned by a later retention feature and is never granted to the application.

## 2. Local Docker Compose

### 2.0 Dev container (recommended for development)

The repository ships a `.devcontainer` with Java 21, Node 22, Maven, the GitHub
CLI and the Docker CLI. Only PostgreSQL runs beside it; nothing is installed on
the host. Open the repository in a dev container and start both processes in
separate terminals:

```bash
cd backend && ./mvnw spring-boot:run      # 127.0.0.1:8080, dev profile
cd frontend && npm run dev                # 0.0.0.0:5173, /api proxied to the backend
```

The container supplies `SPRING_PROFILES_ACTIVE=dev`, the local secrets key file,
`VITE_HOST` and `VITE_API_TARGET`; `post-create.sh` generates the key on first
creation. The dev profile binds the backend to loopback and is the only profile
allowed to issue non-Secure cookies. The container mounts the Docker socket and
must never be used outside development.

Staging and production do not use this container; see
[release.md](release.md) for those environments.

### 2.1 Prepare configuration and the development key

```bash
cd deploy/compose
cp .env.example .env
mkdir -p secrets
openssl rand -out secrets/local.key 32
chmod 600 secrets/local.key
```

Set a strong `K9OPS_DB_PASSWORD` in `.env`. Never commit `.env` or `secrets/`.

### 2.2 Start PostgreSQL and install

```bash
docker compose -f compose.yaml -f compose.dev.yaml up -d postgres
docker compose -f compose.yaml -f compose.dev.yaml run --rm cli install
```

The installer prompts for the administrator email, display name and password
with a non-echoing terminal. It refuses redirected input, password arguments
and a second run. On success it creates the administrator, the singleton policy,
the `k9ops-self` Herd, the `production` Environment and an `INSTALL_COMPLETED`
audit event in one transaction.

### 2.3 Start the application

```bash
docker compose -f compose.yaml -f compose.dev.yaml up -d app edge
docker compose -f compose.yaml -f compose.dev.yaml ps
curl -fsS http://127.0.0.1:8080/actuator/health/readiness
```

Open `http://127.0.0.1:8080` and sign in. The development profile binds to
`127.0.0.1` and explicitly enables insecure cookies for that loopback address
only. The application refuses to start with insecure cookies on any other bind.

## 3. Production Docker Compose

Production uses OpenBao and terminates TLS at a reverse proxy or documented
external edge. The application binds to `127.0.0.1:8080` behind that edge.

### 3.1 Initialize and unseal OpenBao

```bash
docker compose -f compose.yaml -f compose.openbao.yaml up -d openbao
docker compose -f compose.yaml -f compose.openbao.yaml exec openbao \
  bao operator init -key-shares=5 -key-threshold=3
docker compose -f compose.yaml -f compose.openbao.yaml exec openbao \
  bao operator unseal   # repeat with three unseal keys
```

Store the unseal keys and root token outside the host in your password manager
or hardware-backed store. Do not place them in the repository or in Compose
environment files.

### 3.2 Create a least-privilege KV token

```bash
docker compose -f compose.yaml -f compose.openbao.yaml exec openbao \
  bao policy write k9ops - <<'POLICY'
path "secret/data/users/*" {
  capabilities = ["create", "read", "update", "delete"]
}
path "secret/metadata/users/*" {
  capabilities = ["read", "delete", "list"]
}
POLICY

docker compose -f compose.yaml -f compose.openbao.yaml exec openbao \
  bao token create -policy=k9ops -ttl=0 -field=token
```

Put the token in the deployment secret store, not in `.env` committed to git.

### 3.3 Terminate TLS and enable HSTS

Use the sample `Caddyfile` or an equivalent edge:

```bash
docker run --rm -p 443:443 -p 80:80 \
  -v "$PWD/deploy/compose/Caddyfile:/etc/caddy/Caddyfile:ro" \
  -v caddy-data:/data caddy:2
```

Confirm the edge sends `Strict-Transport-Security` and that HTTP redirects to
HTTPS. The application also sends HSTS on secure responses.

### 3.4 Install and start

```bash
docker compose -f compose.yaml -f compose.openbao.yaml build
docker compose -f compose.yaml -f compose.openbao.yaml run --rm cli install
docker compose -f compose.yaml -f compose.openbao.yaml up -d app
```

### 3.5 Verify production hardening and cookies

```bash
docker inspect --format '{{.Config.User}}' $(docker compose ps -q app)
docker inspect --format '{{.HostConfig.ReadonlyRootfs}}' $(docker compose ps -q app)
docker inspect --format '{{.HostConfig.CapDrop}}' $(docker compose ps -q app)
curl -sI https://k9ops.example.com/api/v1/auth/csrf | grep -i strict-transport-security
```

Sign in and confirm the `K9OPS_SESSION` cookie is `HttpOnly`, `Secure` and
`SameSite=Strict`. If the cookie is rejected over plain HTTP, the deployment is
misconfigured: production requires HTTPS.

## 4. Kubernetes with Helm

### 4.1 Namespace and external secrets

```bash
kubectl create namespace k9ops

kubectl -n k9ops create secret generic k9ops-db \
  --from-literal=url='jdbc:postgresql://postgres.example:5432/k9ops' \
  --from-literal=username='k9ops' \
  --from-literal=password='<database password>'

kubectl -n k9ops create secret generic k9ops-openbao \
  --from-literal=address='https://openbao.example:8200' \
  --from-literal=token='<least-privilege token>'
```

Kubernetes Secrets alone are **not** the secrets-management strategy. The
values above are deployment credentials; TOTP seeds are written to and read from
OpenBao through the `SecretsProvider` adapter and never stored in PostgreSQL.

### 4.2 Install the chart with a TLS Ingress

```bash
helm upgrade --install k9ops deploy/helm/k9ops \
  --namespace k9ops \
  -f deploy/helm/k9ops/values.yaml \
  --set ingress.enabled=true \
  --set ingress.hosts[0].host=k9ops.example.com \
  --set ingress.tls.secretName=k9ops-tls
```

The chart applies a non-root user, read-only root filesystem, dropped
capabilities, resource requests/limits and liveness/readiness probes. The
Ingress annotation adds HSTS; the application also emits it.

### 4.3 Run the interactive installer

The installer runs as a one-off Pod, not a Helm hook:

```bash
kubectl apply -f deploy/kubernetes/installer-pod.yaml
kubectl attach -it -n k9ops pod/k9ops-install
kubectl delete pod -n k9ops k9ops-install
```

Then open the Ingress hostname and sign in. Confirm HTTPS and the `Secure`
cookie.

### 4.4 Evaluation-only Kubernetes bundle

For a first look on a bare cluster, the separate `k9ops-eval` umbrella chart
creates throwaway PostgreSQL and an ephemeral OpenBao dev server. It is **not a
production installation path**:

- PostgreSQL has no backup, HA or tuning.
- OpenBao runs in dev mode: it is unsealed, has no persistence, and loses all
  TOTP secrets and other data when the pod restarts.
- TLS uses a self-signed certificate generated inside the pod, and the chart
  uses fixed resource names, so run one evaluation release per namespace.
- `k9ops install` still creates only the administrator and application data; it
  never provisions infrastructure.

```bash
TOKEN=$(openssl rand -hex 24)

helm dependency build deploy/helm/k9ops-eval

helm upgrade --install k9ops-eval deploy/helm/k9ops-eval \
  --namespace k9ops-eval \
  --create-namespace \
  --set k9opsEval.openbaoToken="$TOKEN" \
  --set openbao.server.dev.devRootToken="$TOKEN"

kubectl -n k9ops-eval get pods
```

Wait for PostgreSQL, OpenBao and the application to become ready, then expose
the TLS sidecar on the host loopback:

```bash
kubectl -n k9ops-eval port-forward svc/k9ops-eval 8443:80
```

Open `https://localhost:8443` and accept the self-signed certificate warning.
The application still uses `Secure` cookies and the sidecar sends HSTS, so the
browser behaves as it would behind a production TLS edge.

Create the first administrator by running the CLI inside the already-running
application pod, which already has the database and OpenBao environment:

```bash
POD=$(kubectl -n k9ops-eval get pod -l app.kubernetes.io/name=k9ops \
  -o jsonpath='{.items[0].metadata.name}')
kubectl -n k9ops-eval exec -it "$POD" -- java -jar /app/k9ops.jar cli install
```

Clean up the whole evaluation, including its data:

```bash
helm uninstall k9ops-eval -n k9ops-eval
kubectl -n k9ops-eval delete pvc -l app.kubernetes.io/instance=k9ops-eval
kubectl delete namespace k9ops-eval
```

Use the production chart in §4.2 for anything that must survive a restart.

## 5. Upgrades

Migrations are forward-only. Back up PostgreSQL and OpenBao before upgrading.

```bash
docker compose -f compose.yaml -f compose.openbao.yaml pull
docker compose -f compose.yaml -f compose.openbao.yaml up -d app
```

or:

```bash
helm upgrade k9ops deploy/helm/k9ops -n k9ops -f deploy/helm/k9ops/values.yaml
```

The application runs Flyway under its migration lock at startup and refuses to
serve authenticated traffic until the schema is at the expected version. Verify
that users, policy, the `k9ops-self` Herd, environments and audit history remain
intact after the upgrade.

## 6. Troubleshooting

| Symptom | Check |
|---|---|
| Installer exits `2` | An installation already exists; use the recovery runbook. |
| Installer exits `5` | It needs a real terminal. Use `docker compose run` or `kubectl attach -it`. |
| Readiness stays `503` | PostgreSQL, Flyway history or OpenBao seal/health. |
| App refuses to start with insecure cookies | Bind to `127.0.0.1` for development or use HTTPS in production. |
| Cookie rejected over HTTP | Production requires HTTPS and `Secure` cookies. |
| MFA enrollment fails | OpenBao token scope, mount and reachability. |
| Locked out of the only admin | Follow `docs/operations/recovery.md`. |
