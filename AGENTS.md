# AGENTS.md — K9Ops Agent Rules

Read `constitution.md`, `VISION.md`, `DOMAIN-MODEL.md`, and `DATA-MODEL.md` before writing code, migrations, tests, or plans. `VISION.md` is the binding statement of product scope; `docs/CONCEPTS.md` holds the definitions and reasoning behind it — read it when a concept's meaning or an objective's full commitment matters, but it does not extend scope.

## Non-Negotiables

- **SpecKit workflow:** Follow constitution -> specification -> clarification -> plan -> tasks -> implementation -> validation. Do not silently add features outside the active spec.
- **Modular monolith & boundaries:** Keep strict separation between `domain`, `application`, `adapters` (SSH, secrets, probes, etc.), and `web`/`api`. Enforce layer rules with ArchUnit tests.
- **Security & secrets:** Never store raw secrets/credentials/private keys in code, plain config, logs, or `audit_events`. Redact sensitive fields before logging or auditing. Enforce authentication and RBAC on the backend.
- **Human-controlled operations:** Default to read-only observation first. State-changing/maintenance actions require explicit authorization, target/command allowlisting, and immutable audit entries. `single_operator_mode` must remain opt-in (default `false`) and emit an audit event when used or toggled.
- **Testing:** Write deterministic unit tests, Testcontainers integration tests for persistence/migrations/authz/audit flows, and negative test cases (`403` / domain rejection + audit event) for unauthorized or invalid transitions. Never depend on live production hosts or real production secrets in tests.

## When Writing Code or Specs

- Match the tables, UUIDv7 IDs, enums, canonical identity keys, health roll-up rules, and state machines in `DATA-MODEL.md`.
- Keep changes scoped to the active SpecKit feature and list any assumptions or open questions clearly.
