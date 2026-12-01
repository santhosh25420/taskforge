#!/usr/bin/env bash
set -euo pipefail

environment=${1:-}
digest=${2:-}

case "$environment" in
  uat) port=8081 ;;
  release) port=8082 ;;
  *)
    echo 'Usage: deploy.sh uat|release sha256:<digest>' >&2
    exit 2
    ;;
esac

if [[ ! "$digest" =~ ^sha256:[0-9a-f]{64}$ ]]; then
  echo 'Expected a GHCR sha256 digest.' >&2
  exit 2
fi

deployment_dir="/opt/taskforge/$environment"
if [[ ! -d "$deployment_dir" ]]; then
  echo "Deployment directory does not exist: $deployment_dir" >&2
  exit 1
fi

cd "$deployment_dir"
exec 9>.deploy.lock
if ! flock -n 9; then
  echo "Another $environment deployment is already running." >&2
  exit 1
fi

export TASKFORGE_IMAGE="ghcr.io/santhosh25420/taskforge@$digest"
compose=(
  docker compose
  -p "tf-$environment"
  --env-file .env
  -f compose.yaml
  -f compose.image.yaml
)

"${compose[@]}" config --quiet
"${compose[@]}" pull app
if ! "${compose[@]}" up --no-build --pull never --wait --wait-timeout 180; then
  "${compose[@]}" logs --no-color --tail 100 app db || true
  exit 1
fi

container=$("${compose[@]}" ps -q app)
if [[ -z "$container" ]]; then
  echo 'The application container was not created.' >&2
  exit 1
fi

expected=$(docker image inspect --format '{{.Id}}' "$TASKFORGE_IMAGE")
actual=$(docker inspect --format '{{.Image}}' "$container")
if [[ "$actual" != "$expected" ]]; then
  echo 'The running container does not match the requested image digest.' >&2
  exit 1
fi

curl -fsS --max-time 10 "http://127.0.0.1:$port/actuator/health/readiness"
printf '\n%s %s %s\n' "$(date -u +%FT%TZ)" "$environment" "$TASKFORGE_IMAGE"
