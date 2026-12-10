#!/usr/bin/env bash
# dev 입구 잠금(Caddy basic_auth) 조각을 만든다. deploy.sh dev가 부른다: ./dev-entrance.sh env/caddy/dev-auth.caddy
#
# 기본은 잠금이다 (2026-12-10 결정: 정리 끝날 때까지 dev 입구를 닫아 둔다).
# - DEV_ENTRANCE가 정확히 "open"일 때만 푼다. 값이 없거나 다른 글자(오타 포함)면 잠근다.
#   값은 Parameter Store /charactermap/dev/DEV_ENTRANCE (String)에서 온다. 주인이 직접 넣는 마지막 단계다.
# - 잠글 때는 /charactermap/dev/BASIC_AUTH_USER·BASIC_AUTH_PASSWORD가 꼭 있어야 한다. 없으면 배포를 멈춘다.
# - 비밀번호는 Caddy 해시로만 파일에 쓰고 출력하지 않는다.
# HASH_CMD는 시험에서 가짜 해시 명령을 넣을 때만 쓴다.
set -euo pipefail
out="${1:?사용법: dev-entrance.sh 출력파일}"
if [[ "${DEV_ENTRANCE:-}" == open ]]; then
  printf '# dev 입구 열림 (Parameter Store DEV_ENTRANCE=open)\n' > "$out"
  echo "dev 입구: 열림 (DEV_ENTRANCE=open)"
  exit 0
fi
: "${BASIC_AUTH_USER:?/charactermap/dev/BASIC_AUTH_USER 가 없어요 (입구 잠금에 필요)}"
: "${BASIC_AUTH_PASSWORD:?/charactermap/dev/BASIC_AUTH_PASSWORD 가 없어요 (입구 잠금에 필요)}"
hash_cmd="${HASH_CMD:-docker run --rm caddy:2 caddy hash-password}"
hash="$($hash_cmd --plaintext "$BASIC_AUTH_PASSWORD")"
[[ -n "$hash" ]] || { echo "basic_auth 해시를 만들지 못했어요" >&2; exit 1; }
printf 'basic_auth {\n\t%s %s\n}\n' "$BASIC_AUTH_USER" "$hash" > "$out.tmp"
mv "$out.tmp" "$out"
echo "dev 입구: 잠금 (basic_auth)"
