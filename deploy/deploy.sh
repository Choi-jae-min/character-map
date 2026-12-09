#!/usr/bin/env bash
# 서버(EC2)에서 실행: ./deploy.sh dev  또는  ./deploy.sh prod
# 1) Parameter Store에서 비밀번호를 읽어 env/*.env 로 만든다
# 2) Postgres를 켜고, 환경별 DB 사용자·데이터베이스가 없으면 만든다
# 3) Caddy 설정(dev 잠금, 운영 주소)을 만들고 새 백엔드 이미지로 바꿔 켠다
set -euo pipefail
# cron·SSM에서 실행돼도 snap으로 깐 aws를 찾게
export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/snap/bin:$PATH"
ENV="${1:?사용법: ./deploy.sh dev|prod}"
[[ "$ENV" == dev || "$ENV" == prod ]] || { echo "dev 또는 prod만 돼요" >&2; exit 1; }
cd "$(dirname "$0")"
REGION="${AWS_REGION:-ap-northeast-2}"
umask 077
mkdir -p env/caddy

# Parameter Store 경로 하나를 KEY='값' 줄로 바꿔 파일에 쓴다.
fetch() {
  local path="$1" out="$2"
  aws ssm get-parameters-by-path --region "$REGION" --path "$path" --with-decryption \
    --query 'Parameters[].[Name,Value]' --output text |
  while IFS=$'\t' read -r name value; do
    [[ -z "$name" ]] && continue
    if [[ "$value" == *"'"* ]]; then echo "${name}: 값에 작은따옴표(')는 쓸 수 없어요" >&2; exit 1; fi
    printf "%s='%s'\n" "${name##*/}" "$value"
  done > "$out.tmp"
  mv "$out.tmp" "$out"
}
fetch /charactermap/shared/ env/shared.env
fetch "/charactermap/$ENV/" "env/$ENV.env"
[[ -f env/dev.env ]] || : > env/dev.env
[[ -f env/prod.env ]] || : > env/prod.env

set -a; . env/shared.env; . "env/$ENV.env"; set +a
: "${POSTGRES_PASSWORD:?/charactermap/shared/POSTGRES_PASSWORD 가 없어요}"
: "${DEV_HOST:?/charactermap/shared/DEV_HOST 가 없어요}"
: "${DB_PASSWORD:?/charactermap/$ENV/DB_PASSWORD 가 없어요}"

# docker compose가 Caddyfile 주소를 채울 때 읽는 파일 (비밀번호는 넣지 않는다)
printf "DEV_HOST=%s\nPROD_HOST=%s\n" "$DEV_HOST" "${PROD_HOST:-}" > .env

# Postgres 켜고 준비될 때까지 기다리기
docker compose up -d postgres
for _ in $(seq 1 60); do
  docker compose exec -T postgres pg_isready -U postgres -q && break
  sleep 2
done

# 환경별 DB 사용자와 데이터베이스 (이미 있으면 비밀번호만 맞춘다)
docker compose exec -T postgres psql -U postgres -q -v ON_ERROR_STOP=1 \
  -v role="cm_$ENV" -v pw="$DB_PASSWORD" -v db="charactermap_$ENV" <<'SQL'
SELECT format('CREATE ROLE %I LOGIN', :'role') WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'role') \gexec
SELECT format('ALTER ROLE %I PASSWORD %L', :'role', :'pw') \gexec
SELECT format('CREATE DATABASE %I OWNER %I', :'db', :'role') WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db') \gexec
SQL

# Caddy 설정 조각 만들기
if [[ "$ENV" == dev ]]; then
  : "${BASIC_AUTH_USER:?/charactermap/dev/BASIC_AUTH_USER 가 없어요}"
  : "${BASIC_AUTH_PASSWORD:?/charactermap/dev/BASIC_AUTH_PASSWORD 가 없어요}"
  hash="$(docker run --rm caddy:2 caddy hash-password --plaintext "$BASIC_AUTH_PASSWORD")"
  printf 'basic_auth {\n\t%s %s\n}\n' "$BASIC_AUTH_USER" "$hash" > env/caddy/dev-auth.caddy
else
  : "${PROD_HOST:?/charactermap/shared/PROD_HOST 가 없어요}"
  printf '%s {\n\thandle /api/* {\n\t\treverse_proxy backend-prod:8080\n\t}\n\thandle /ws/* {\n\t\treverse_proxy backend-prod:8080\n\t}\n\thandle {\n\t\treverse_proxy web-prod:80\n\t}\n}\n' "$PROD_HOST" > env/caddy/prod-site.caddy
fi
[[ -f env/caddy/dev-auth.caddy ]] || printf 'respond "dev 준비 중" 503\n' > env/caddy/dev-auth.caddy
chmod 644 env/caddy/*.caddy; chmod 755 env/caddy

# 새 백엔드가 켜질 때 Flyway가 표를 바꾸므로, 바꾸기 전 DB를 서버 디스크에 한 벌 남긴다 (최근 5개만).
# 되살리기: docker compose exec -T postgres pg_restore -U postgres -d charactermap_$ENV --clean < backups/파일
mkdir -p backups
docker compose exec -T postgres pg_dump -U postgres -Fc "charactermap_$ENV" > "backups/$ENV-$(date -u +%Y%m%dT%H%M%SZ).dump"
ls -1t backups/"$ENV"-*.dump | tail -n +6 | xargs -r rm --

# 새 이미지로 백엔드·화면 바꾸기
docker compose --profile "$ENV" pull "backend-$ENV" "web-$ENV"
docker compose --profile "$ENV" up -d "backend-$ENV" "web-$ENV"

# Caddy 켜기 (이미 켜져 있으면 설정만 다시 읽기)
docker compose up -d caddy
for i in $(seq 1 10); do
  docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile >/dev/null 2>&1 && break
  [[ $i == 10 ]] && { echo "Caddy 설정 다시 읽기 실패" >&2; docker compose logs --tail 30 caddy >&2; exit 1; }
  sleep 2
done

docker image prune -f >/dev/null
echo "backend-$ENV, web-$ENV 배포 완료"
