#!/usr/bin/env bash
set -euo pipefail

# SSH 액션에서 서버로 배포 설정을 전달
cd -- "${WORK_DIRECTORY:?Deployment directory is required}"
[[ -f .env ]] || { echo 'Server .env is missing.' >&2; exit 1; }
chmod 600 .env
sudo -n mkdir -p ./uploads ./logs
sudo -n chown 10001:10001 ./uploads ./logs
sudo -n chmod 0755 ./uploads
sudo -n chmod 0700 ./logs

compose() {
  sudo -n docker compose --env-file .env -f compose.prod.yml "$@"
}

printf '%s' "${GHCR_PAT:?GHCR_PAT is required}" \
  | sudo -n docker login ghcr.io --username "${GHCR_USERNAME:?GHCR_USERNAME is required}" --password-stdin

compose pull dc-exhibition-api
compose up -d --wait --wait-timeout 300
# Bind-mounted configuration changes do not recreate existing containers.
compose kill --signal SIGHUP prometheus
compose restart --no-deps grafana
