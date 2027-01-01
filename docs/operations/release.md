# K9Ops Release and Deployment Runbook

This runbook covers the containerized delivery pipeline: how an image is built,
validated, signed, promoted to staging and released to production, and how to
roll back or recover when something goes wrong.

The pipeline changes no application behaviour, API contract or schema. The
identity runbook remains [install.md](install.md).

## 1. Environments

| Environment | Where | Compose files | Project | Reachable at | Secrets |
|---|---|---|---|---|---|
| `dev` | Dev container | `compose.devcontainer.yaml` | `k9ops-dev` | `http://localhost:5173` (Vite), `127.0.0.1:55432` (Postgres) | Development values only |
| `test` | CI runner | `compose.yaml` + `compose.dev.yaml` | `k9ops-e2e-<run>` | `127.0.0.1:8080` | Throw-away values |
| `staging` | Maintainer's machine | `compose.yaml` + `compose.openbao.yaml` + `compose.staging.yaml` | `k9ops-stg` | `https://k9ops.localhost:8443` | OpenBao |
| `prod` | Debian server | `compose.yaml` + `compose.openbao.yaml` + `compose.prod.yaml` | `k9ops` | `https://<K9OPS_PUBLIC_HOST>` | OpenBao |

Only the edge proxy publishes a host port in staging and production. The
application itself is never reachable from the host; it binds `0.0.0.0` inside
the Compose network and trusts `X-Forwarded-For` only from the edge subnet.

Staging and production use different Compose project names, bridge subnets and
volumes, so they can run on the same Docker engine without collisions.

## 2. Pipeline overview

```mermaid
flowchart LR
  pr[Pull request] -->|ci.yml| verify[Backend, front end, Helm,<br/>Compose, security gates]
  main[Merge to main] -->|publish.yml| build[Build once<br/>sha-&lt;sha&gt;]
  tag[Push v* tag] -->|publish.yml| build
  build --> scan[Trivy, SBOM, Cosign]
  scan --> push[Push to GHCR<br/>record digest]
  push --> e2e[Install + Playwright<br/>against the digest]
  e2e -->|main| staging[Deploy staging<br/>automatic]
  e2e -->|v* tag| approval{production<br/>environment}
  approval --> prod[Deploy production<br/>by digest]
```

Key properties:

- `ci.yml` runs on pull requests only. It never publishes or deploys.
- `publish.yml` builds the image **once**, pushes it, and records the digest. The
  digest is the only reference any deployment accepts.
- `deploy.yml` is a reusable workflow: it joins the tailnet as an ephemeral
  `tag:ci` node, copies the Compose files to the host over SSH and runs
  `deploy/scripts/deploy.sh` there.
- Production deployment lives behind the `production` GitHub Environment, so a
  maintainer must approve it.

## 3. One-time host preparation

Repeat on the staging machine and on the Debian server.

### 3.1 Deployment user

```bash
sudo useradd --create-home --shell /bin/bash deploy
sudo usermod -aG docker deploy
```

Docker group membership is root-equivalent. Treat `deploy` as an
infrastructure administrator and give it no other privileges. Do not allow
password sign-in; the only key authorized is the CI deploy key.

### 3.2 Layout

`deploy.yml` writes to these paths on the host:

```text
/opt/k9ops/compose/     # copied from deploy/compose on every deployment
/opt/k9ops/scripts/     # copied from deploy/scripts on every deployment
/etc/k9ops/<env>.env    # operator-owned, mode 0600
/var/lib/k9ops/         # current-digest, deployments.log, deploy.lock
/var/backups/k9ops/     # pre-deployment pg_dump files
```

Create the operator-owned paths once:

```bash
sudo install -d -o deploy -g deploy -m 0700 /etc/k9ops
sudo install -d -o deploy -g deploy -m 0755 /var/lib/k9ops /var/backups/k9ops
```

### 3.3 Environment files

Copy the templates and fill in real values. Never commit these files.

```bash
sudo install -o root -g deploy -m 0640 deploy/compose/env/staging.env.example /etc/k9ops/staging.env
sudo install -o root -g deploy -m 0640 deploy/compose/env/prod.env.example /etc/k9ops/prod.env
sudo -e /etc/k9ops/staging.env
sudo -e /etc/k9ops/prod.env
```

The deploy user must be able to read them but not write them. `deploy.sh` never
writes to the environment file: `K9OPS_IMAGE` is injected at deploy time from
the digest the workflow passes in.

Production additionally requires `K9OPS_PUBLIC_HOST` reachable from clients.

### 3.4 Registry access

The host pulls from GHCR with its own token, not the workflow's:

```bash
sudo -u deploy bash -lc 'echo "<read-only PAT>" | docker login ghcr.io -u <github-user> --password-stdin'
```

Create a classic personal access token with only `read:packages`. Store it in the
deploy user's password manager entry; it is not part of any repo or workflow.

### 3.5 OpenBao

Staging and production both use OpenBao. The first time:

```bash
cd /opt/k9ops/compose
set -a; . /etc/k9ops/prod.env; set +a
docker compose -p k9ops --env-file /etc/k9ops/prod.env \
  -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml up -d openbao
docker compose -p k9ops -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml \
  exec openbao bao operator init -key-shares=5 -key-threshold=3
```

Unseal is a manual operator action, never automated:

```bash
docker compose ... exec openbao bao operator unseal   # three times
```

If OpenBao stays sealed, the application cannot read TOTP seeds, the readiness
probe fails and `deploy.sh` rolls back. Unseal, then re-run the deployment.

Then create the key-value mount, the policy and the token the application uses.
TOTP seeds are stored under `secret/data/users/<id>/mfa/totp`, so the token needs
write and delete on that subtree; it must never be the root token.

```bash
cd /opt/k9ops/compose
set -a; . /etc/k9ops/prod.env; set +a
docker compose -p k9ops -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml \
  exec -e BAO_TOKEN="<root token>" openbao bao secrets enable -path=secret kv-v2

docker compose -p k9ops -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml \
  exec openbao sh -c 'cat > /tmp/k9ops-policy.hcl' <<'HCL'
path "secret/data/users/*" {
  capabilities = ["create", "read", "update", "patch", "delete"]
}
path "secret/metadata/users/*" {
  capabilities = ["read", "list", "delete"]
}
HCL

docker compose -p k9ops -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml \
  exec -e BAO_TOKEN="<root token>" openbao bao policy write k9ops /tmp/k9ops-policy.hcl

docker compose -p k9ops -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml \
  exec -e BAO_TOKEN="<root token>" openbao bao token create -orphan -policy=k9ops \
    -ttl=0 -display-name=k9ops-app -field=token
```

Put the resulting token in `/etc/k9ops/<environment>.env` as
`K9OPS_OPENBAO_TOKEN`, then `chmod 600` that file. Rotating the token means
repeating `bao token create` and updating the env file; no image rebuild is
needed.

### 3.6 Staging certificate trust

Staging terminates TLS with Caddy's internal CA. Export and trust it once per
client machine:

```bash
docker compose -p k9ops-stg ... cp edge:/data/caddy/pki/authorities/local/root.crt ./root.crt
# macOS
sudo security add-trusted-cert -d -r trustRoot -k /Library/Keychains/System.keychain root.crt
# Debian
sudo cp root.crt /usr/local/share/ca-certificates/k9ops-staging.crt && sudo update-ca-certificates
```

## 4. GitHub configuration

### 4.1 Environments

Create `staging` and `production` under **Settings > Environments**.

- `production`: add required reviewers (the maintainer) and restrict it to the
  `main` branch and `v*` tags. This is the production approval gate.
- `staging`: no reviewers; deployments are automatic from `main`.

### 4.2 Secrets

Add these to both environments (or to the repository, except where the value
differs per host — in that case use environment secrets):

| Secret | Purpose |
|---|---|
| `TS_OAUTH_CLIENT_ID` | Tailscale OAuth client for ephemeral CI nodes |
| `TS_OAUTH_SECRET` | Tailscale OAuth client secret |
| `DEPLOY_SSH_HOST` | Tailnet name or IP of the host |
| `DEPLOY_SSH_USER` | `deploy` |
| `DEPLOY_SSH_KEY` | Private key whose public half is in `deploy`'s `authorized_keys` |
| `DEPLOY_SSH_KNOWN_HOSTS` | Optional pinned `known_hosts` entry; `ssh-keyscan` is used when absent |

`DEPLOY_SSH_HOST`, `DEPLOY_SSH_USER` and `DEPLOY_SSH_KEY` differ per environment,
so keep them as **environment** secrets, not repository secrets.

### 4.3 Tailscale

Create an OAuth client scoped to `tag:ci` and add an ACL that allows only SSH to
the two deployment hosts:

```jsonc
{
  "tagOwners": { "tag:ci": ["autogroup:admin"], "tag:server": ["autogroup:admin"] },
  "grants": [
    { "src": ["tag:ci"], "dst": ["tag:server"], "ip": ["tcp:22"] }
  ]
}
```

Nothing else should be reachable from `tag:ci`. The workflow node is ephemeral
and disappears when the job ends.

### 4.4 Branch protection

On `main`, require the CI checks (`Backend verify`, `Front end`, `Helm charts`,
`Compose overlays`, `Security gates`) and require review. `ci.yml` is the only
workflow that runs for pull requests.

## 5. Releasing

### 5.1 Staging (automatic)

Merging to `main` runs `Publish` and then `Deploy staging` with the digest that
the E2E gate exercised. Follow the run at **Actions > Publish**.

Verify:

```bash
curl -fsS --cacert root.crt https://k9ops.localhost:8443/actuator/health/readiness
ssh deploy@<staging-host> 'cat /var/lib/k9ops/current-digest'
```

### 5.2 Production (tag + approval)

```bash
git tag -a v0.1.0 -m "K9Ops 0.1.0"
git push origin v0.1.0
```

The tag builds and publishes `0.1.0`, `0.1`, `latest` and `sha-<sha>`, all at the
same digest, and then waits on the `production` environment. Approve the
deployment. The workflow deploys the digest — never a tag — so what reaches the
server is byte-for-byte what passed scanning and E2E.

### 5.3 What the host does

`deploy/scripts/deploy.sh <env> <image@sha256:…>`:

1. takes an exclusive lock in `/var/lib/k9ops/deploy.lock`;
2. reads `/etc/k9ops/<env>.env`;
3. writes a `pg_dump -Fc` of the running database to `/var/backups/k9ops`
   (skipped only when Postgres is not running, i.e. first install);
4. `docker compose pull` and `up -d --wait` with the new digest;
5. probes `/actuator/health/readiness` through the edge for up to 300 seconds;
6. records the digest in `/var/lib/k9ops/current-digest` and appends a line to
   `/var/lib/k9ops/deployments.log`;
7. on failure, re-`up`s the previous digest and exits non-zero.

Re-running with the digest that is already deployed is a no-op for the running
containers and still leaves a fresh backup.

## 6. Rollback

Automatic rollback happens inside `deploy.sh`. To roll back manually — for
example after a data problem that surfaced after the probe passed — deploy the
previous digest explicitly:

```bash
cat /var/lib/k9ops/current-digest        # digest that is running now
tail -n 5 /var/lib/k9ops/deployments.log # previous digests, newest last
/opt/k9ops/scripts/deploy.sh prod ghcr.io/tsourbier/k9ops@sha256:<previous>
```

Rollback is bounded by the migration contract: Flyway migrations are
forward-only, so a release must be expand/contract compatible with the previous
release for a rollback to be safe. When a migration drops or renames a column,
rollback requires restoring the pre-deployment dump instead:

```bash
cd /opt/k9ops/compose
set -a; . /etc/k9ops/prod.env; set +a
docker compose -p k9ops --env-file /etc/k9ops/prod.env \
  -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml up -d postgres
docker compose -p k9ops --env-file /etc/k9ops/prod.env \
  -f compose.yaml -f compose.openbao.yaml -f compose.prod.yaml \
  exec -T postgres pg_restore -U "$K9OPS_DB_USER" -d "$K9OPS_DB_NAME" --clean --if-exists \
  < /var/backups/k9ops/prod-<timestamp>.dump
```

## 7. Backups and secrets

- Database dumps are functional backups only, retained 14 days.
- MFA secrets and other credentials live in OpenBao, **not** in PostgreSQL.
  Restoring a production dump into staging without the matching OpenBao data
  leaves users unable to complete MFA challenges; reset MFA or copy the KV
  entries deliberately.
- Back up the OpenBao unseal keys and root token outside the host. Losing them
  means losing every stored secret.
- The `caddy-data` volume holds the staging local CA and the production
  certificates. Losing it invalidates the staging trust you distributed.

## 8. Verifying a release

```bash
# Signature and provenance (keyless, GitHub OIDC)
cosign verify ghcr.io/tsourbier/k9ops@sha256:<digest> \
  --certificate-identity-regexp 'https://github.com/tsourbier/k9ops/.*' \
  --certificate-oidc-issuer https://token.actions.githubusercontent.com

# What the host recorded
ssh deploy@<host> 'cat /var/lib/k9ops/current-digest; tail -n 3 /var/lib/k9ops/deployments.log'

# Readiness through the edge
curl -fsS https://<host>/actuator/health/readiness
```

## 9. Troubleshooting

| Symptom | Likely cause | Action |
|---|---|---|
| Workflow cannot reach the host | Tailscale ACL or OAuth tag wrong | Check the `tag:ci` grant and that the OAuth client is scoped to `tag:ci` |
| `Permission denied (publickey)` | Deploy key not in `deploy`'s `authorized_keys` | Re-add `DEPLOY_SSH_KEY`'s public half |
| `docker: permission denied` on the host | `deploy` is not in the `docker` group | `sudo usermod -aG docker deploy`, then re-login |
| Readiness probe times out, app container restarts | OpenBao sealed or unreachable | Unseal OpenBao, re-run the deployment |
| Readiness fails only in production | `K9OPS_PUBLIC_HOST` does not resolve or ACME could not issue | Check DNS/80/443; use the operator-certificate Caddyfile variant |
| Staging certificate warning | Local CA not trusted on the client | Re-export `root.crt` and trust it |
| Deploy refused with "another deployment holds …" | A previous run was killed | Confirm no deploy is running, then `sudo rm -rf /var/lib/k9ops/deploy.lock` |
| Rollback re-deploys the broken digest | `.current-digest` was not updated (expected on failure) | Use `deployments.log` to pick the last good digest |

## 10. Break-glass manual deploy

When Actions is unavailable, run the same script the pipeline runs:

```bash
ssh deploy@<host>
docker login ghcr.io -u <github-user>
DIGEST=$(docker buildx imagetools inspect ghcr.io/tsourbier/k9ops:sha-<sha> --format '{{json .Manifest.Digest}}' | tr -d '"')
/opt/k9ops/scripts/deploy.sh prod "ghcr.io/tsourbier/k9ops@${DIGEST}"
```

Record the digest in the incident notes. The next automated deployment compares
it with `/var/lib/k9ops/current-digest` and behaves normally.
