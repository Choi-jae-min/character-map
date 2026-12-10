#!/usr/bin/env bash
# dev의 관계도·작품을 모두 지우는 도구 (2026-12-10 주인 승인: dev 사이트 charactermap_dev만. 계정은 지우지 않음).
# 운영(prod)과 다른 환경에는 쓰지 않는다. 서버(/srv/character-map)에서 ubuntu 사용자로 돌린다. 자세한 절차: deploy/README.md
#
#   tools/dev-remove-maps.sh preview
#       아무것도 바꾸지 않는다. 지울 관계도·작품 번호와 표마다 지울 줄 수를 removal/preview-<때>.txt에 남기고 보여 준다.
#   tools/dev-remove-maps.sh backup
#       pg_dump -Fc로 backups/dev-before-removal-<때>.dump를 만들고 pg_restore --list로 되살릴 수 있는지 본다.
#   tools/dev-remove-maps.sh run --preview <미리보기 파일> --backup <덤프 파일> --host <DEV_HOST> --yes-delete-dev-maps
#       미리보기에 적힌 번호만 한 트랜잭션으로 지운다. 백업은 미리보기보다 나중에 만든 것이어야 한다.
#
# 서버가 켜질 때 자동으로 지우는 길, DB 전체를 비우는 길은 없다. 비밀번호를 출력하지 않는다.
set -euo pipefail
export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/snap/bin:$PATH"
cd "$(dirname "$0")/.."
readonly DB=charactermap_dev
readonly STATE=removal
umask 077

die() { echo "멈춤: $*" >&2; exit 1; }
for a in "$@"; do [[ "$a" == *prod* ]] && die "prod가 들어간 값은 받지 않아요: $a"; done

q() { docker compose exec -T postgres psql -U postgres -d "$DB" -v ON_ERROR_STOP=1 -qtAX "$@"; }

# dev인지 확인: 주소와 DB 이름, 그리고 이번 변경(V6, 예시 데이터 끔)이 dev에 배포됐는지.
check_env() {
  [[ -f env/shared.env ]] || die "env/shared.env가 없어요. /srv/character-map에서 돌려 주세요."
  set -a; . env/shared.env; set +a
  [[ -n "${DEV_HOST:-}" ]] || die "DEV_HOST가 없어요."
  [[ "$DEV_HOST" != "${PROD_HOST:-}" ]] || die "DEV_HOST와 PROD_HOST가 같아요."
  [[ "$(q -c 'SELECT current_database()')" == "$DB" ]] || die "DB가 $DB가 아니에요."
  [[ "$(q -c "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '6' AND success")" == 1 ]] \
    || die "V6(운영자 삭제 기록·예시 데이터 끔)이 dev에 배포되기 전이에요. 예전 이미지는 빈 DB에 예시 관계도를 다시 넣어요."
}

ids_now()   { q -c "SELECT COALESCE(string_agg(id::text, ',' ORDER BY id), '') FROM map"; }
works_now() { q -c "SELECT COALESCE(string_agg(id::text, ',' ORDER BY id), '') FROM work"; }
valid_ids() { [[ "$1" =~ ^([0-9]+(,[0-9]+)*)?$ ]] || die "번호 목록 모양이 이상해요: $1"; }

counts() {
  docker compose exec -T postgres psql -U postgres -d "$DB" -v ON_ERROR_STOP=1 -qX -P footer=off \
    -v ids="${1:--1}" -v work_ids="${2:--1}" -f - < tools/dev-remove-maps-count.sql
}

# 덤프가 비어 있지 않고 pg_restore가 목차를 읽을 수 있으며 지울 표의 데이터가 들어 있는지. sha256이 있으면 맞는지.
verify_backup() {
  local f="$1"
  [[ -s "$f" ]] || die "백업 파일이 없거나 비었어요: $f"
  if [[ -f "$f.sha256" ]]; then sha256sum -c --quiet "$f.sha256" || die "백업 파일이 바뀌었어요: $f"; fi
  local list
  list="$(docker compose exec -T postgres pg_restore --list < "$f")" || die "pg_restore --list가 실패했어요: $f"
  for t in map work snapshot character_card account admin_removal; do
    grep -q "TABLE DATA public $t " <<<"$list" || die "백업에 $t 데이터가 없어요: $f"
  done
}

cmd="${1:-}"; shift || true
case "$cmd" in
  preview)
    check_env
    mkdir -p "$STATE"
    ids="$(ids_now)"; wids="$(works_now)"
    valid_ids "$ids"; valid_ids "$wids"
    out="$STATE/preview-$(date -u +%Y%m%dT%H%M%SZ).txt"
    {
      echo "host=$DEV_HOST"
      echo "db=$DB"
      echo "map_ids=$ids"
      echo "work_ids=$wids"
      echo "--- 지울 줄 수 (keep:은 남김)"
      counts "$ids" "$wids"
    } > "$out"
    cat "$out"
    echo
    echo "미리보기: $out"
    echo "다음: tools/dev-remove-maps.sh backup"
    ;;
  backup)
    check_env
    mkdir -p backups
    f="backups/dev-before-removal-$(date -u +%Y%m%dT%H%M%SZ).dump"
    docker compose exec -T postgres pg_dump -U postgres -Fc "$DB" > "$f"
    verify_backup "$f"
    sha256sum "$f" > "$f.sha256"
    echo "백업: $f ($(stat -c %s "$f") 바이트), pg_restore --list 확인 끝"
    ;;
  run)
    preview="" backup="" host="" yes=""
    while [[ $# -gt 0 ]]; do
      case "$1" in
        --preview) preview="$2"; shift 2 ;;
        --backup) backup="$2"; shift 2 ;;
        --host) host="$2"; shift 2 ;;
        --yes-delete-dev-maps) yes=1; shift ;;
        *) die "모르는 값: $1" ;;
      esac
    done
    [[ -n "$yes" ]] || die "--yes-delete-dev-maps가 있어야 지워요."
    [[ -f "$preview" ]] || die "--preview 파일이 없어요."
    [[ -n "$backup" ]] || die "--backup 파일이 필요해요."
    check_env
    [[ "$host" == "$DEV_HOST" ]] || die "--host가 DEV_HOST와 달라요."
    grep -qx "host=$DEV_HOST" "$preview" || die "미리보기의 주소가 지금 DEV_HOST와 달라요."
    grep -qx "db=$DB" "$preview" || die "미리보기의 DB가 $DB가 아니에요."
    [[ "$backup" -nt "$preview" ]] || die "백업이 미리보기보다 먼저 만들어졌어요. backup을 다시 돌려 주세요."
    verify_backup "$backup"
    ids="$(sed -n 's/^map_ids=//p' "$preview")"; wids="$(sed -n 's/^work_ids=//p' "$preview")"
    valid_ids "$ids"; valid_ids "$wids"
    [[ -n "$ids$wids" ]] || { echo "지울 관계도·작품이 없어요."; exit 0; }
    now="$(ids_now)"
    if [[ "$now" != "$ids" ]]; then
      echo "주의: 미리보기 뒤로 관계도 목록이 바뀌었어요. 미리보기에 있던 번호만 지워요." >&2
      echo "  미리보기: $ids" >&2
      echo "  지금:     $now" >&2
    fi
    log="$STATE/run-$(date -u +%Y%m%dT%H%M%SZ).txt"
    {
      echo "preview=$preview"
      echo "backup=$backup"
      echo "map_ids=$ids"
      echo "work_ids=$wids"
      echo "--- 지우기 전"
      counts "$ids" "$wids"
    } > "$log"
    # -1: 파일 전체가 한 트랜잭션. 하나라도 실패하면 아무것도 지워지지 않는다.
    docker compose exec -T postgres psql -U postgres -d "$DB" -v ON_ERROR_STOP=1 -1 -qX \
      -v ids="${ids:--1}" -v work_ids="${wids:--1}" -f - < tools/dev-remove-maps.sql
    { echo "--- 지운 뒤"; counts "$ids" "$wids"; } >> "$log"
    cat "$log"
    echo
    echo "기록: $log"
    ;;
  *)
    sed -n '2,13p' "$0" >&2
    exit 2
    ;;
esac
