# CLI Contract: Installer and Administrative Recovery

**Feature**: [spec.md](../spec.md)
**Plan**: [plan.md](../plan.md)

The `k9ops` CLI is the only supported way to create the first administrator. It is a one-off process that runs with deployment-level access to the database and secrets provider. It never listens on a network port and never exposes an unauthenticated setup endpoint.

## 1. Invocation

The same application image provides two entry points:

- The web entry point starts the API and SPA.
- The CLI entry point is `k9ops` and accepts the subcommands below.

The CLI must run in an interactive terminal. Password input is read from a non-echoing prompt, not from a command-line argument, environment variable, pipe or file.

```text
k9ops <command> [options]
```

Global options:

| Option | Description |
|---|---|
| `--help` | Show command help. |
| `--version` | Print the application version and exit. |
| `--verbose` | Emit additional non-secret diagnostics. Never emits credentials. |

## 2. Configuration

Configuration is supplied by the deployment, not by the interactive prompts.

| Variable | Required | Description |
|---|---|---|
| `K9OPS_DB_URL` | Yes | PostgreSQL JDBC URL. |
| `K9OPS_DB_USER` | Yes | Database role. Must not be a superuser or the audit-retention role. |
| `K9OPS_DB_PASSWORD` | Yes | Database password. Read from the process environment; never printed. |
| `K9OPS_SECRETS_PROVIDER` | Yes | `openbao` or `local`. |
| `K9OPS_OPENBAO_ADDR` | When `openbao` | OpenBao base URL. |
| `K9OPS_OPENBAO_TOKEN` | When `openbao` | Deployment-scoped token with least-privilege KV access. |
| `K9OPS_LOCAL_SECRET_KEY_FILE` | When `local` | Path to a 32-byte AES-GCM key file with `0600` permissions. Development and CI only. |
| `K9OPS_TRUSTED_PROXIES` | No | Comma-separated CIDRs whose `X-Forwarded-For` is trusted. Empty by default. |

The CLI must fail closed if a required variable is missing, a secret file is readable by group or others, or the secrets provider is unreachable.

## 3. Commands

### 3.1 `k9ops install`

Create the first administrator and complete the installation.

**Preconditions**

- The database is reachable.
- Flyway migrations are at the expected version; the CLI may run pending migrations under Flyway's lock.
- The configured secrets provider is reachable.
- No completed installation exists: `system_settings.id = 1` is absent, `installation_completed_at` is null, and no active administrator exists.

**Prompts**

1. Administrator email address.
2. Administrator display name.
3. Administrator password.
4. Password confirmation.

The password prompt must not echo. The CLI must reject a password supplied through a command-line option or a redirected stdin.

**Transaction**

1. Acquire a PostgreSQL transaction advisory lock for the installation key.
2. Re-check the preconditions inside the transaction.
3. Validate the email, display name and password.
4. Create the administrator with role `ADMIN`, `active = TRUE`, `must_change_password = FALSE`, an Argon2id hash and `password_changed_at = now()`.
5. Insert the singleton system policy with documented defaults, `installation_completed_at = now()` and `updated_by_user_id = administrator.id`.
6. Insert the `k9ops-self` Herd with `is_system_managed = TRUE`.
7. Insert the default `production` Environment for that Herd.
8. Append an `INSTALL_COMPLETED` audit event with actor `SYSTEM`.
9. Commit.

**Output**

```text
K9Ops installation completed.
Administrator: admin@example.com
The web interface is ready. Sign in with the password you entered.
```

No password, hash or secret reference is printed.

**Exit codes**

| Code | Meaning |
|---|---|
| `0` | Installation completed. |
| `2` | Installation is already complete; nothing was changed. |
| `3` | Invalid input. |
| `4` | Database or secrets provider unavailable. |
| `5` | Interactive terminal required. |
| `1` | Unexpected failure. The transaction was rolled back. |

### 3.2 `k9ops admin reset-mfa --email <email>`

Reset a user's TOTP enrolment when the user has lost their authenticator. This is the host-level break-glass path for the last administrator.

**Behaviour**

- Require an interactive confirmation naming the target email.
- Resolve the target by normalized email.
- Delete the TOTP seed through the secrets provider.
- Set `mfa_enabled = FALSE`, `mfa_secret_ref = NULL`, `mfa_enrolled_at = NULL`.
- Revoke all sessions for the target.
- Append a `USER_MFA_RESET` audit event with actor `SYSTEM` and `details_json.channel = "cli"`.
- Do not reset the password.
- Print a confirmation without any secret.

**Exit codes**: `0` success, `3` invalid input, `4` dependency unavailable, `6` target not found, `1` unexpected failure.

### 3.3 `k9ops admin reset-password --email <email>`

Issue a one-time temporary password for a user who cannot sign in.

**Behaviour**

- Require an interactive confirmation naming the target email.
- Generate a cryptographically random temporary password of at least 20 characters.
- Store only its Argon2id hash.
- Set `must_change_password = TRUE` and `password_changed_at = now()`.
- Revoke all sessions for the target.
- Append a `USER_PASSWORD_RESET` audit event with actor `SYSTEM` and `details_json.channel = "cli"`.
- Print the temporary password once to the terminal. It is never stored in plaintext or retrievable again.
- The user must change it at next sign-in.

**Exit codes**: `0` success, `3` invalid input, `4` dependency unavailable, `6` target not found, `1` unexpected failure.

### 3.4 `k9ops admin unlock --email <email>`

Clear temporary sign-in throttling for a user.

**Behaviour**

- Require an interactive confirmation naming the target email.
- Delete the subject's `login_attempts` rows for the current throttle window.
- Do not delete source-wide attempts for other subjects.
- Append a `USER_UNLOCKED` audit event with actor `SYSTEM` and `details_json.channel = "cli"`.
- Print a confirmation.

**Exit codes**: `0` success, `3` invalid input, `4` dependency unavailable, `6` target not found, `1` unexpected failure.

### 3.5 `k9ops status`

Print the installation state without exposing personal data. This is an optional operational helper; it is not part of the M-01/M-02 acceptance criteria.

**Output**

```text
Installed: yes
Schema version: <flyway version>
Secrets provider: reachable
Active administrators: <count>
Active users: <count>
```

The command never prints emails, names, hashes or secret references.

**Exit codes**: `0` success, `4` dependency unavailable, `1` unexpected failure.

## 4. Security rules

- The CLI never accepts a password as a command-line argument, environment variable, pipe or file. It must use a non-echoing interactive prompt.
- The CLI must not write passwords, temporary passwords, TOTP seeds or session tokens to logs, audit records, crash output or shell history.
- The CLI must not expose an HTTP listener, setup endpoint or remote shell.
- The CLI requires deployment-level database and secrets access. It is not a substitute for user authentication.
- Every administrative CLI action is audited with actor `SYSTEM` and `details_json.channel = "cli"`.
- The CLI refuses to run if it cannot distinguish a real terminal from a redirected stream.
- The CLI exits non-zero on any refusal and leaves the database unchanged.

## 5. Deployment examples

### Docker Compose

```bash
docker compose run --rm k9ops-cli install
docker compose run --rm k9ops-cli admin reset-mfa --email admin@example.com
docker compose run --rm k9ops-cli admin reset-password --email admin@example.com
```

### Kubernetes

The installer runs as a one-off interactive Pod, not as a Helm hook and not automatically during release. The Pod manifest sets `stdin: true`, `tty: true`, `restartPolicy: Never`, and `envFrom` references to the application ConfigMap, database Secret and OpenBao Secret:

```bash
kubectl apply -f deploy/kubernetes/installer-pod.yaml
kubectl attach -it -n k9ops pod/k9ops-install
kubectl delete pod -n k9ops k9ops-install
```

The same pattern is used for recovery commands. The Pod must have database and secrets-provider access and must not be exposed through a Service or Ingress.

## 6. Audit mapping

| Command | Audit action | Actor | Target |
|---|---|---|---|
| `install` success | `INSTALL_COMPLETED` | `SYSTEM` | `INSTALLATION` |
| `install` refused | `INSTALL_REFUSED` | `SYSTEM` | `INSTALLATION` |
| `admin reset-mfa` | `USER_MFA_RESET` | `SYSTEM` | `USER` |
| `admin reset-password` | `USER_PASSWORD_RESET` | `SYSTEM` | `USER` |
| `admin unlock` | `USER_UNLOCKED` | `SYSTEM` | `USER` |

CLI audit details include `channel: "cli"` and the command name. They never include credentials or secret references.
