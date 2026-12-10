# K9Ops Recovery Runbook

Recovery uses the `k9ops` CLI on the host, with deployment-level database and
secrets-provider access. It never exposes a network setup endpoint and never
accepts a password as an argument.

Every recovery action requires an interactive terminal and a confirmation that
names the target email. Every action is audited with actor `SYSTEM` and
`details_json.channel = "cli"`.

## 1. Reset a lost authenticator (MFA)

Use this when a user, including the only administrator, has lost their TOTP
authenticator.

```bash
docker compose run --rm cli admin reset-mfa --email admin@example.com
```

or in Kubernetes:

```bash
kubectl run -it --rm k9ops-recovery -n k9ops \
  --image k9ops:0.1.0 --restart=Never \
  --overrides='{"spec":{"containers":[{"name":"k9ops-recovery","stdin":true,"tty":true,"command":["java","-jar","/app/k9ops.jar","cli","admin","reset-mfa","--email","admin@example.com"],"envFrom":[{"configMapRef":{"name":"k9ops-config"}},{"secretRef":{"name":"k9ops-db"}},{"secretRef":{"name":"k9ops-openbao"}}]}]}}'
```

The command deletes the TOTP seed through the secrets provider, clears
`mfa_enabled`, `mfa_secret_ref`, `mfa_enrolled_at` and
`mfa_enrollment_started_at`, revokes all sessions and records `USER_MFA_RESET`.
The user must re-enroll at the next sign-in. The password is not changed.

## 2. Issue a one-time temporary password

Use this when a user cannot sign in and email delivery is not available.

```bash
docker compose run --rm cli admin reset-password --email user@example.com
```

The command generates a 24-character cryptographically random temporary
password, stores only its Argon2id hash, sets `must_change_password = TRUE`, sets
`password_changed_at`, revokes all sessions, records `USER_PASSWORD_RESET`, and
prints the temporary password once to the terminal. The user must change it at
the next sign-in. The plaintext is never stored or retrievable again.

## 3. Clear sign-in throttling

Use this when a legitimate user is locked out after repeated failed attempts.

```bash
docker compose run --rm cli admin unlock --email user@example.com
```

The command deletes that subject's `login_attempts` rows for the current
throttle window, does not delete source-wide attempts for other subjects, and
records `USER_UNLOCKED`.

## 4. Status

```bash
docker compose run --rm cli status
```

Prints installation state, schema version, secrets-provider reachability and
active user counts without exposing emails, names, hashes or references. This is
an optional operational helper, not part of the M-01/M-02 acceptance criteria.

## 5. Last-administrator break-glass

If the only administrator cannot sign in:

1. Reset MFA with `admin reset-mfa`.
2. If the password is also lost, reset it with `admin reset-password`.
3. Sign in with the temporary password, change it, and re-enroll MFA.
4. Review the audit trail for `USER_MFA_RESET`, `USER_PASSWORD_RESET` and
   `SESSION_REVOKED` events with actor `SYSTEM` and `channel = "cli"`.

The database and secrets provider must be reachable. Do not disable the audit
trigger, edit `users` directly, or place credentials in shell history. If the
secrets provider is unavailable, fix it first; the application refuses to claim
readiness while it is unreachable.

## 6. What recovery does not do

- It does not delete users or audit events.
- It does not bypass the last-active-administrator rule.
- It does not create a second administrator.
- It does not expose an HTTP listener.
- It does not print secrets, hashes or session tokens.
