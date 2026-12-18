#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."

if [[ $# -lt 1 ]]; then
  echo "Usage: ./load-test/run.sh <script.js> [k6 args...]" >&2
  exit 1
fi

SCRIPT_NAME="$1"
shift

SCRIPT_PATH="load-test/scripts/${SCRIPT_NAME}"
[[ -f "${SCRIPT_PATH}" ]] || { echo "Load test script not found: ${SCRIPT_PATH}" >&2; exit 1; }

if [[ "$(docker inspect -f '{{.State.Running}}' dc-exhibition-api-local 2>/dev/null || echo false)" != "true" ]]; then
  ./scripts/run-local.sh
fi

if [[ -z "${LOAD_TEST_BASE_URL:-}" ]]; then
  for _ in $(seq 1 30); do
    if curl -fsS http://localhost:8080/actuator/health >/dev/null 2>&1; then
      break
    fi
    sleep 2
  done

  if ! curl -fsS http://localhost:8080/actuator/health >/dev/null 2>&1; then
    echo "Local API is not healthy at http://localhost:8080/actuator/health" >&2
    exit 1
  fi
fi

MSYS_NO_PATHCONV=1 docker compose -f load-test/compose.load-test.yml run --rm k6 run "${SCRIPT_NAME}" "$@"
