#!/usr/bin/env bash
# Phase 5 DoD: create admin -> login -> generate key -> activate -> validate -> disable -> validate fails.
#
#   npm run admin:create          # once, interactive
#   ADMIN_USER=you ADMIN_PASS=... bash scripts/smoke.sh http://localhost:4000
#
# Needs curl and jq. Windows users can run the equivalent scripts/smoke.mjs with plain Node.
set -euo pipefail

BASE="${1:-${BASE_URL:-http://localhost:4000}}"
BASE="${BASE%/}"
USER_NAME="${ADMIN_USER:?set ADMIN_USER}"
PASSWORD="${ADMIN_PASS:?set ADMIN_PASS}"

JAR="$(mktemp)"
trap 'rm -f "$JAR"' EXIT

api() { # method path [body]
  curl -sS -o /tmp/drip-smoke-body -w '%{http_code}' \
    -X "$1" "$BASE$2" \
    -H 'x-requested-with: drip-admin' \
    ${3:+-H 'content-type: application/json' -d "$3"} \
    -b "$JAR" -c "$JAR"
}

body() { cat /tmp/drip-smoke-body; }

expect() { # label actual expected
  if [ "$2" = "$3" ]; then
    echo "PASS  $1 — HTTP $2"
  else
    echo "FAIL  $1 — expected HTTP $3, got $2: $(body)" >&2
    exit 1
  fi
}

expect "$(api GET /api/v1/health)" 200 "health"

expect "$(api POST /api/v1/admin/login "{\"username\":\"$USER_NAME\",\"password\":\"$PASSWORD\"}")" 200 "admin login"

expect "$(api POST /api/v1/admin/keys '{"count":1,"maxDevices":2,"note":"smoke test"}')" 201 "create key"
KEY="$(body | jq -r '.keys[0].key')"
KEY_ID="$(body | jq -r '.keys[0].id')"
cat <<EOF
PASS  key format — $KEY

EOF

DEVICE_ID="$(uuidgen | tr 'A-Z' 'a-z')"
LICENSE="{\"key\":\"$KEY\",\"deviceId\":\"$DEVICE_ID\",\"deviceLabel\":\"smoke\",\"appVersionCode\":1}"

expect "$(api POST /api/v1/license/activate "$LICENSE")" 200 "activate"
[ "$(body | jq -r '.status')" = "ACTIVE" ] && echo "PASS  activate status — ACTIVE"
[ -n "$(body | jq -r '.receipt // empty')" ] && echo "PASS  receipt — signed payload returned"

expect "$(api POST /api/v1/license/validate "$LICENSE")" 200 "validate"

expect "$(api PATCH "/api/v1/admin/keys/$KEY_ID" '{"enabled":false}')" 200 "disable key"

expect "$(api POST /api/v1/license/validate "$LICENSE")" 403 "validate after disable"
[ "$(body | jq -r '.error.code')" = "KEY_DISABLED" ] && echo "PASS  error code — KEY_DISABLED"

expect "$(api GET /api/v1/admin/stats)" 200 "admin stats"
expect "$(api GET /api/v1/admin/audit)" 200 "audit log"

echo
echo "All smoke steps passed."
