#!/usr/bin/env bash
# Runs once per dev container creation: install dependencies into the named
# volumes so reinstalling the container does not re-download them.
set -euo pipefail

# The development profile needs a local secrets key; it is git-ignored.
install -d -m 700 /workspaces/k9ops/deploy/compose/secrets
[ -f /workspaces/k9ops/deploy/compose/secrets/local.key ] ||
  openssl rand -out /workspaces/k9ops/deploy/compose/secrets/local.key 32
chmod 600 /workspaces/k9ops/deploy/compose/secrets/local.key

cd /workspaces/k9ops/frontend
npm ci

# Browsers land in ~/.cache/ms-playwright inside the container, which is not
# persisted; this is the only download that repeats after a rebuild.
npx playwright install --with-deps chromium

cd /workspaces/k9ops/backend
./mvnw -q -B -DskipTests dependency:go-offline
