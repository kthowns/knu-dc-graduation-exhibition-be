#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
[[ -f .env ]] || { echo 'Copy .env.example to .env and fill in the values first.' >&2; exit 1; }
mkdir -p ./logs
docker compose --env-file .env -f compose.local.yml config --quiet
docker compose --env-file .env -f compose.local.yml up -d --build --wait --wait-timeout 180
