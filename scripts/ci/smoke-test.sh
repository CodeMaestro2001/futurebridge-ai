#!/usr/bin/env bash

set -Eeuo pipefail

WEB_BASE_URL="${WEB_BASE_URL:-http://127.0.0.1:3000}"
API_BASE_URL="${API_BASE_URL:-http://127.0.0.1:8080}"
AI_BASE_URL="${AI_BASE_URL:-}"
CONNECT_TIMEOUT_SECONDS="${CONNECT_TIMEOUT_SECONDS:-3}"
REQUEST_TIMEOUT_SECONDS="${REQUEST_TIMEOUT_SECONDS:-10}"
PYTHON_BIN="${PYTHON_BIN:-python3}"

for command in curl docker "$PYTHON_BIN"; do
    if ! command -v "$command" >/dev/null 2>&1; then
        echo "ERROR: required command is unavailable: $command" >&2
        exit 1
    fi
done

for variable in POSTGRES_USER POSTGRES_PASSWORD DB_NAME DB_USERNAME DB_PASSWORD KNOWLEDGE_DB_NAME KNOWLEDGE_DB_USERNAME KNOWLEDGE_DB_PASSWORD; do
    if [[ -z "${!variable:-}" ]]; then
        echo "ERROR: required database variable is not set: $variable" >&2
        exit 1
    fi
done

compose=(docker compose)
if [[ -n "${COMPOSE_ENV_FILE:-}" ]]; then
    compose+=(--env-file "$COMPOSE_ENV_FILE")
fi

response_file="$(mktemp)"
trap 'rm -f "$response_file"' EXIT
RESPONSE_BODY=""

request() {
    local label="$1"
    local url="$2"
    local expected_code="$3"
    local actual_code

    actual_code="$(curl \
        --silent \
        --show-error \
        --connect-timeout "$CONNECT_TIMEOUT_SECONDS" \
        --max-time "$REQUEST_TIMEOUT_SECONDS" \
        --output "$response_file" \
        --write-out '%{http_code}' \
        "$url")"

    if [[ "$actual_code" != "$expected_code" ]]; then
        echo "ERROR: $label returned HTTP $actual_code; expected $expected_code" >&2
        exit 1
    fi

    RESPONSE_BODY="$(<"$response_file")"
    echo "PASS: $label returned HTTP $actual_code"
}

assert_json() {
    local label="$1"
    local document="$2"
    local path="$3"
    local expected="$4"

    "$PYTHON_BIN" - "$label" "$document" "$path" "$expected" <<'PY'
import json
import sys

label, raw_document, path, expected = sys.argv[1:]
try:
    value = json.loads(raw_document)
    for component in path.split("."):
        value = value[component]
except (json.JSONDecodeError, KeyError, TypeError) as error:
    raise SystemExit(f"ERROR: {label} did not contain valid JSON path {path}: {error}")

if str(value) != expected:
    raise SystemExit(
        f"ERROR: {label} JSON path {path} was {value!r}; expected {expected!r}"
    )
print(f"PASS: {label} reports {path}={expected}")
PY
}

request "Next.js frontend" "$WEB_BASE_URL/" "200"

request "Next.js health" "$WEB_BASE_URL/api/health" "200"
assert_json "Next.js health" "$RESPONSE_BODY" "status" "UP"

request "Spring Boot health" "$API_BASE_URL/actuator/health" "200"
assert_json "Spring Boot health" "$RESPONSE_BODY" "status" "UP"

request "Spring Boot liveness" "$API_BASE_URL/actuator/health/liveness" "200"
assert_json "Spring Boot liveness" "$RESPONSE_BODY" "status" "UP"

request "Spring Boot readiness" "$API_BASE_URL/actuator/health/readiness" "200"
assert_json "Spring Boot readiness" "$RESPONSE_BODY" "status" "UP"

if [[ -n "$AI_BASE_URL" ]]; then
    request "FastAPI liveness" "$AI_BASE_URL/health" "200"
    ai_health="$RESPONSE_BODY"
    request "FastAPI readiness" "$AI_BASE_URL/ready" "200"
    ai_readiness="$RESPONSE_BODY"
else
    ai_health="$("${compose[@]}" exec -T ai-service python -c \
        "import urllib.request; print(urllib.request.urlopen('http://127.0.0.1:8000/health', timeout=5).read().decode())")"
    ai_readiness="$("${compose[@]}" exec -T ai-service python -c \
        "import urllib.request; print(urllib.request.urlopen('http://127.0.0.1:8000/ready', timeout=5).read().decode())")"
    echo "PASS: FastAPI liveness and readiness returned HTTP 200 inside the container"
fi
assert_json "FastAPI liveness" "$ai_health" "status" "UP"
assert_json "FastAPI readiness" "$ai_readiness" "status" "UP"
assert_json "FastAPI readiness" "$ai_readiness" "dependencies.knowledgeDatabase" "UP"
assert_json "FastAPI readiness" "$ai_readiness" "dependencies.pgvector" "UP"

request "Spring aggregate status" "$API_BASE_URL/api/v1/system/status" "200"
backend_status="$RESPONSE_BODY"
assert_json "Spring aggregate status" "$backend_status" "status" "UP"
assert_json "Spring aggregate status" "$backend_status" "services.applicationDatabase" "UP"
assert_json "Spring aggregate status" "$backend_status" "services.aiService" "UP"
assert_json "Spring aggregate status" "$backend_status" "services.knowledgeDatabase" "UP"

request "Next.js complete status chain" "$WEB_BASE_URL/api/system/status" "200"
frontend_status="$RESPONSE_BODY"
assert_json "Next.js complete status chain" "$frontend_status" "status" "UP"
assert_json "Next.js complete status chain" "$frontend_status" "services.applicationDatabase" "UP"
assert_json "Next.js complete status chain" "$frontend_status" "services.aiService" "UP"
assert_json "Next.js complete status chain" "$frontend_status" "services.knowledgeDatabase" "UP"

app_identity="$("${compose[@]}" exec -T -e PGPASSWORD="$DB_PASSWORD" postgres \
    psql -X -v ON_ERROR_STOP=1 -U "$DB_USERNAME" -d "$DB_NAME" -Atc \
    "SELECT current_database() || '|' || current_user")"
if [[ "$app_identity" != "$DB_NAME|$DB_USERNAME" ]]; then
    echo "ERROR: Spring database identity verification failed" >&2
    exit 1
fi
echo "PASS: Spring database identity is correct"

knowledge_identity="$("${compose[@]}" exec -T -e PGPASSWORD="$KNOWLEDGE_DB_PASSWORD" postgres \
    psql -X -v ON_ERROR_STOP=1 -U "$KNOWLEDGE_DB_USERNAME" -d "$KNOWLEDGE_DB_NAME" -Atc \
    "SELECT current_database() || '|' || current_user")"
if [[ "$knowledge_identity" != "$KNOWLEDGE_DB_NAME|$KNOWLEDGE_DB_USERNAME" ]]; then
    echo "ERROR: FastAPI database identity verification failed" >&2
    exit 1
fi
echo "PASS: FastAPI database identity is correct"

if "${compose[@]}" exec -T -e PGPASSWORD="$DB_PASSWORD" postgres \
    psql -X -v ON_ERROR_STOP=1 -U "$DB_USERNAME" -d "$KNOWLEDGE_DB_NAME" -Atc "SELECT 1" \
    >/dev/null 2>&1; then
    echo "ERROR: API database role can access the knowledge database" >&2
    exit 1
fi

if "${compose[@]}" exec -T -e PGPASSWORD="$KNOWLEDGE_DB_PASSWORD" postgres \
    psql -X -v ON_ERROR_STOP=1 -U "$KNOWLEDGE_DB_USERNAME" -d "$DB_NAME" -Atc "SELECT 1" \
    >/dev/null 2>&1; then
    echo "ERROR: AI database role can access the application database" >&2
    exit 1
fi
echo "PASS: cross-database isolation is enforced"

role_flags="$("${compose[@]}" exec -T -e PGPASSWORD="$POSTGRES_PASSWORD" postgres \
    psql -X -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d postgres -Atc \
    "SELECT count(*) FROM pg_roles WHERE rolname IN ('$DB_USERNAME', '$KNOWLEDGE_DB_USERNAME') AND NOT rolsuper AND NOT rolcreatedb AND NOT rolcreaterole")"
if [[ "$role_flags" != "2" ]]; then
    echo "ERROR: application database roles are not least privilege" >&2
    exit 1
fi
echo "PASS: application database roles have no cluster administration privileges"

echo "All FutureBridge CI smoke tests passed."
