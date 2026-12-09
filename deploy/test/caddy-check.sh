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

# 3) 그 설정으로 Caddy를 켜고 가짜 백엔드(backend-prod:8080, web-prod:80) 앞에서 본문 상한 경계를 본다.
STUB_IMAGE="${STUB_IMAGE:-python:3.12-alpine}"
PORT="${PORT:-18089}"
net="cm-caddy-check-$$"
cleanup() { docker rm -f "$net-caddy" "$net-stub" >/dev/null 2>&1 || true; docker network rm "$net" >/dev/null 2>&1 || true; rm -rf "$work"; }
trap cleanup EXIT
docker network create "$net" >/dev/null
docker run -d --name "$net-stub" --network "$net" --network-alias backend-prod --network-alias web-prod \
  -v "$(hostpath "$root/deploy/test"):/stub:ro" "$STUB_IMAGE" python -u /stub/stub.py >/dev/null
docker run -d --name "$net-caddy" --network "$net" -p "127.0.0.1:$PORT:80" "${caddy_mounts[@]}" "$CADDY_IMAGE" >/dev/null
for _ in $(seq 1 30); do
  curl -s -o /dev/null "http://127.0.0.1:$PORT/" -H "Host: prod.test" && break
  sleep 1
done

head -c 2000000 /dev/zero > "$work/photo-ok"
head -c 2000001 /dev/zero > "$work/photo-over"
head -c 65536 /dev/zero > "$work/other-ok"
head -c 65537 /dev/zero > "$work/other-over"

fail=0
# send <이름> <기대 코드> <curl 인자...>
send() {
  local name="$1" want="$2"; shift 2
  local got
  got="$(curl -s -o "$(hostpath "$work/out")" -w '%{http_code}' -H "Host: prod.test" "$@" || true)"
  printf '%-36s want %s got %s  %s\n' "$name" "$want" "$got" "$(head -c 60 "$work/out" | tr -d '\n')"
  [[ "$got" == "$want" ]] || fail=1
}
url="http://127.0.0.1:$PORT"
echo "== 본문 상한 경계 (Content-Length, Expect 없이 본문까지 보냄)"
send "photo PUT 2000000"  200 -X PUT -H "Expect:" -H "Content-Type: image/jpeg" --data-binary "@$(hostpath "$work/photo-ok")"    "$url/api/snapshots/7/photo?name=a.jpg"
send "photo PUT 2000001"  413 -X PUT -H "Expect:" -H "Content-Type: image/jpeg" --data-binary "@$(hostpath "$work/photo-over")"  "$url/api/snapshots/7/photo?name=a.jpg"
send "ops POST 65536"     200 -X POST -H "Expect:" -H "Content-Type: application/json" --data-binary "@$(hostpath "$work/other-ok")"   "$url/api/maps/1/ops"
send "ops POST 65537"     413 -X POST -H "Expect:" -H "Content-Type: application/json" --data-binary "@$(hostpath "$work/other-over")" "$url/api/maps/1/ops"
echo "== chunked"
send "photo PUT chunked 2000000" 200 -X PUT -H "Expect:" -H "Transfer-Encoding: chunked" --data-binary "@$(hostpath "$work/photo-ok")"   "$url/api/snapshots/7/photo"
send "photo PUT chunked 2000001" 413 -X PUT -H "Expect:" -H "Transfer-Encoding: chunked" --data-binary "@$(hostpath "$work/photo-over")" "$url/api/snapshots/7/photo"
echo "== 정상 요청"
send "GET /"                     200 "$url/"
send "GET /api/snapshots/7/photo" 200 "$url/api/snapshots/7/photo"
send "WebSocket /ws/maps/1"      101 --max-time 3 -H "Connection: Upgrade" -H "Upgrade: websocket" -H "Sec-WebSocket-Version: 13" -H "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==" "$url/ws/maps/1"
[[ $fail == 0 ]] && echo "모두 기대와 같음" || { echo "기대와 다른 결과가 있어요" >&2; docker logs "$net-caddy" 2>&1 | tail -20 >&2; exit 1; }
