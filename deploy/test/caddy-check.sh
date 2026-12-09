#!/usr/bin/env bash
# deploy.sh가 만드는 운영 Caddy 설정을 로컬에서 확인한다. 서버·AWS·SSM은 건드리지 않는다.
#   bash deploy/test/caddy-check.sh
# 1) prod-site.sh로 운영 사이트 조각을 임시 폴더에 만든다 (deploy.sh prod와 같은 코드)
# 2) 서버와 같은 자리(/etc/caddy, /etc/caddy-generated)에 놓고 caddy validate
set -euo pipefail
export MSYS_NO_PATHCONV=1   # Windows Git Bash에서 /etc/... 경로를 바꾸지 않게
CADDY_IMAGE="${CADDY_IMAGE:-caddy:2}"
root="$(cd "$(dirname "$0")/../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
hostpath() { if command -v cygpath >/dev/null; then cygpath -m "$1"; else echo "$1"; fi; }

# 시험용 주소. http://를 붙여 인증서 발급 없이 80번으로 받는다.
DEV_HOST="http://dev.test"
PROD_HOST="http://prod.test"
mkdir -p "$work/gen"
bash "$root/deploy/prod-site.sh" "$PROD_HOST" > "$work/gen/prod-site.caddy"
printf 'respond "dev 준비 중" 503\n' > "$work/gen/dev-auth.caddy"
echo "== 만든 prod-site.caddy"
cat "$work/gen/prod-site.caddy"

caddy_mounts=(-v "$(hostpath "$root/deploy/caddy"):/etc/caddy:ro" -v "$(hostpath "$work/gen"):/etc/caddy-generated:ro"
  -e DEV_HOST="$DEV_HOST" -e PROD_HOST="$PROD_HOST")

echo "== caddy validate"
docker run --rm "${caddy_mounts[@]}" "$CADDY_IMAGE" caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile

# 서버처럼 https 주소(도메인)로 만들어도 설정이 맞는지
echo "== caddy validate (https 주소)"
bash "$root/deploy/prod-site.sh" "prod.example.com" > "$work/gen/prod-site.caddy"
docker run --rm "${caddy_mounts[@]}" -e PROD_HOST=prod.example.com -e DEV_HOST=dev.example.com \
  "$CADDY_IMAGE" caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile 2>&1 | tail -n 1
bash "$root/deploy/prod-site.sh" "$PROD_HOST" > "$work/gen/prod-site.caddy"
