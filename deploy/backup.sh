#!/usr/bin/env bash
# 매일 새벽 cron으로 실행: dev·운영 DB를 pg_dump 해서 S3에 올린다.
# 보관 기간(30일)은 S3 버킷의 수명 주기 규칙으로 정한다.
# 되살리기: aws s3 cp s3://버킷/prod/날짜.dump - | docker compose exec -T postgres pg_restore -U postgres -d charactermap_prod --clean
set -euo pipefail
# cron·SSM에서 실행돼도 snap으로 깐 aws를 찾게
export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/snap/bin:$PATH"
cd "$(dirname "$0")"
set -a; . env/shared.env; set +a
: "${BACKUP_BUCKET:?/charactermap/shared/BACKUP_BUCKET 가 없어요}"
REGION="${AWS_REGION:-ap-northeast-2}"
day="$(date -u +%F)"
for env in dev prod; do
  db="charactermap_$env"
  exists="$(docker compose exec -T postgres psql -U postgres -tAc "SELECT 1 FROM pg_database WHERE datname='$db'")"
  [[ "$exists" == 1 ]] || continue
  docker compose exec -T postgres pg_dump -U postgres -Fc "$db" |
    aws s3 cp - "s3://$BACKUP_BUCKET/$env/$day.dump" --region "$REGION" --only-show-errors
  echo "$db → s3://$BACKUP_BUCKET/$env/$day.dump"
done
