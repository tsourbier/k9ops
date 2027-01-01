#!/usr/bin/env bash
# Runs `k9ops install` against a throw-away stack for the end-to-end gate.
#
# The installer deliberately requires a real terminal, refuses piped input and
# masks the password prompts with Console.readPassword, which flushes anything
# queued before the prompt appears. pty-driver.py therefore allocates a
# pseudo-terminal and answers each prompt only once it has been printed.
# Nothing here weakens the installer: there is still no non-interactive path and
# no password on the command line.
set -Eeuo pipefail

BASE_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
COMPOSE_DIR=${COMPOSE_DIR:-$BASE_DIR/compose}
DRIVER=$BASE_DIR/scripts/pty-driver.py

: "${K9OPS_E2E_EMAIL:?K9OPS_E2E_EMAIL is required}"
: "${K9OPS_E2E_PASSWORD:?K9OPS_E2E_PASSWORD is required}"
ADMIN_NAME=${K9OPS_E2E_NAME:-K9Ops E2E Administrator}

command -v python3 >/dev/null || {
  echo "python3 is required to drive the installer prompt" >&2
  exit 1
}

answers=$(mktemp)
log=$(mktemp)
trap 'rm -f "$answers" "$log"' EXIT
chmod 600 "$answers"

K9OPS_E2E_EMAIL=$K9OPS_E2E_EMAIL K9OPS_E2E_PASSWORD=$K9OPS_E2E_PASSWORD ADMIN_NAME=$ADMIN_NAME \
  python3 - >"$answers" <<'PY'
import json, os

email = os.environ["K9OPS_E2E_EMAIL"]
password = os.environ["K9OPS_E2E_PASSWORD"]
name = os.environ["ADMIN_NAME"]
print(json.dumps([
    {"prompt": "Administrator email: ", "answer": email},
    {"prompt": "Administrator display name: ", "answer": name},
    {"prompt": "Administrator password: ", "answer": password},
    {"prompt": "Confirm password: ", "answer": password},
]))
PY

set +e
python3 "$DRIVER" "$answers" "--timeout=${K9OPS_E2E_INSTALL_TIMEOUT:-300}" -- \
  docker compose --project-directory "$COMPOSE_DIR" \
  -f "$COMPOSE_DIR/compose.yaml" -f "$COMPOSE_DIR/compose.dev.yaml" \
  run --rm cli install 2>&1 | tee "$log"
status=${PIPESTATUS[0]}
set -e

if [ "$status" -eq 2 ] && grep -q 'already installed' "$log"; then
  echo "K9Ops was already installed; continuing"
  exit 0
fi

if [ "$status" -ne 0 ] || ! grep -q 'K9Ops installation completed.' "$log"; then
  echo "installation failed (exit $status)" >&2
  tail -n 50 "$log" >&2
  exit 1
fi

echo "K9Ops installation completed for $K9OPS_E2E_EMAIL"
