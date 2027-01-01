#!/usr/bin/env bash
# Rolling deployment for one host. Runs on the deployment host, not in CI.
#
#   1. read /etc/k9ops/<environment>.env
#   2. dump the database to /var/backups/k9ops
#   3. pull the exact digest and recreate the stack
#   4. probe readiness through the edge
#   5. roll back to the previous digest when the probe fails
#
# Re-running with the digest that is already deployed is a no-op.
set -Eeuo pipefail

readonly PROGRAM=${0##*/}

log() { printf '%s %s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$*" >&2; }
die() { log "error: $*"; exit 1; }

usage() {
  cat >&2 <<'USAGE'
Usage: deploy.sh <staging|prod> <image@sha256:digest>

Environment overrides: K9OPS_ENV_DIR (default /etc/k9ops),
K9OPS_STATE_DIR (default /var/lib/k9ops), K9OPS_BACKUP_DIR
(default /var/backups/k9ops), K9OPS_DEPLOY_TIMEOUT (default 300 seconds,
the readiness budget).
USAGE
  exit 2
}

[ $# -eq 2 ] || usage
ENVIRONMENT=$1
IMAGE=$2

[[ $IMAGE =~ ^[a-z0-9._/-]+@sha256:[a-f0-9]{64}$ ]] || die "image must be pinned by digest: $IMAGE"

case $ENVIRONMENT in
  staging) OVERLAY=compose.staging.yaml ;;
  prod) OVERLAY=compose.prod.yaml ;;
  *) usage ;;
esac

BASE_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
COMPOSE_DIR=$BASE_DIR/compose
ENV_FILE=${K9OPS_ENV_DIR:-/etc/k9ops}/$ENVIRONMENT.env
STATE_DIR=${K9OPS_STATE_DIR:-/var/lib/k9ops}
BACKUP_DIR=${K9OPS_BACKUP_DIR:-/var/backups/k9ops}
TIMEOUT=${K9OPS_DEPLOY_TIMEOUT:-300}
CURRENT=$STATE_DIR/current-digest
LOCK_DIR=$STATE_DIR/deploy.lock

[ -r "$ENV_FILE" ] || die "cannot read $ENV_FILE"
[ -f "$COMPOSE_DIR/$OVERLAY" ] || die "missing $COMPOSE_DIR/$OVERLAY"
command -v docker >/dev/null || die "docker is not on PATH"
command -v curl >/dev/null || die "curl is not on PATH"

set -a
# shellcheck disable=SC1090
. "$ENV_FILE"
set +a

: "${COMPOSE_PROJECT_NAME:?COMPOSE_PROJECT_NAME must be set in $ENV_FILE}"
: "${K9OPS_DB_NAME:?K9OPS_DB_NAME must be set in $ENV_FILE}"
: "${K9OPS_DB_USER:?K9OPS_DB_USER must be set in $ENV_FILE}"

export K9OPS_IMAGE=$IMAGE

COMPOSE=(docker compose --project-directory "$COMPOSE_DIR" --env-file "$ENV_FILE"
  -f "$COMPOSE_DIR/compose.yaml" -f "$COMPOSE_DIR/compose.openbao.yaml" -f "$COMPOSE_DIR/$OVERLAY")

install -d -m 755 "$STATE_DIR" "$BACKUP_DIR"

# Directory locks work on macOS and Linux; flock(1) is not on macOS by default.
if ! mkdir "$LOCK_DIR" 2>/dev/null; then
  die "another deployment holds $LOCK_DIR; remove it only if no deploy is running"
fi
cleanup() { rm -rf "$LOCK_DIR" "$STATE_DIR/current-digest.tmp"; }
trap cleanup EXIT

previous_digest() {
  if [ -f "$CURRENT" ]; then
    cat "$CURRENT"
  fi
}

backup_database() {
  if [ "${K9OPS_SKIP_BACKUP:-false}" = "true" ]; then
    log "backup skipped by K9OPS_SKIP_BACKUP"
    return
  fi
  if ! "${COMPOSE[@]}" ps --status running --services 2>/dev/null | grep -qx postgres; then
    log "postgres is not running yet; nothing to dump"
    return
  fi
  local file tmp
  file=$BACKUP_DIR/$ENVIRONMENT-$(date -u +%Y%m%dT%H%M%SZ).dump
  tmp=$file.partial
  log "dumping the database to $file"
  if ! "${COMPOSE[@]}" exec -T postgres pg_dump -U "$K9OPS_DB_USER" -d "$K9OPS_DB_NAME" -Fc >"$tmp"; then
    rm -f "$tmp"
    die "database dump failed; the running stack was left untouched"
  fi
  mv "$tmp" "$file"
  chmod 600 "$file"
  find "$BACKUP_DIR" -maxdepth 1 -name "$ENVIRONMENT-*.dump" -mtime +14 -delete 2>/dev/null || true
}

wait_for_readiness() {
  local deadline=$((SECONDS + TIMEOUT)) url insecure="" resolve=()
  case $ENVIRONMENT in
    staging)
      # Caddy matches the site block on the host name, so the request must carry
      # it even though it is dialled on the loopback address.
      local host=${K9OPS_STAGING_HOST:-k9ops.localhost} port=${K9OPS_EDGE_PORT:-8443}
      url=https://$host:$port/actuator/health/readiness
      insecure="-k"
      resolve=(--resolve "$host:$port:127.0.0.1")
      ;;
    prod)
      : "${K9OPS_PUBLIC_HOST:?K9OPS_PUBLIC_HOST must be set in $ENV_FILE}"
      url=https://$K9OPS_PUBLIC_HOST/actuator/health/readiness
      [ "${K9OPS_PROBE_INSECURE:-false}" = "true" ] && insecure="-k"
      ;;
  esac
  while [ "$SECONDS" -lt "$deadline" ]; do
    # shellcheck disable=SC2086
    if curl -fsS $insecure ${resolve[@]+"${resolve[@]}"} --max-time 5 "$url" >/dev/null 2>&1; then
      log "readiness probe passed: $url"
      return 0
    fi
    sleep 5
  done
  log "readiness probe never passed: $url"
  return 1
}

rollback() {
  local previous
  previous=$(previous_digest)
  if [ -z "$previous" ] || [ "$previous" = "$IMAGE" ]; then
    log "no previous digest to restore"
    return 0
  fi
  log "restoring the previous digest $previous"
  if K9OPS_IMAGE=$previous "${COMPOSE[@]}" up -d --wait --wait-timeout "$TIMEOUT" >&2; then
    log "rollback to $previous is healthy"
  else
    log "rollback to $previous did not become healthy; manual intervention required"
  fi
}

log "deploying $IMAGE to $ENVIRONMENT (project $COMPOSE_PROJECT_NAME)"
backup_database

log "pulling the published digest"
"${COMPOSE[@]}" pull --quiet

log "recreating the stack"
if "${COMPOSE[@]}" up -d --wait --wait-timeout "$TIMEOUT" --remove-orphans && wait_for_readiness; then
  printf '%s\n' "$IMAGE" >"$STATE_DIR/current-digest.tmp"
  mv "$STATE_DIR/current-digest.tmp" "$CURRENT"
  chmod 644 "$CURRENT"
  printf '%s\t%s\t%s\t%s\n' \
    "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$ENVIRONMENT" "$IMAGE" "${DEPLOYED_BY:-local}" \
    >>"$STATE_DIR/deployments.log"
  log "deployment succeeded"
  exit 0
fi

log "deployment failed; rolling back"
rollback || true
exit 1
