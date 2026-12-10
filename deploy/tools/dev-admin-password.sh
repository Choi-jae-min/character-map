#!/usr/bin/env bash
# dev 운영자 계정의 임시 비밀번호를 서버에서 만들어 Parameter Store SecureString에만 넣는다 (2026-12-10 주인 승인: dev만).
# 이미 있으면 아무것도 바꾸지 않는다 (여러 번 돌려도 같음). 비밀번호는 화면·로그·파일에 남기지 않는다.
# 주인은 AWS 콘솔(Systems Manager → 파라미터 스토어 → /charactermap/dev/ADMIN_PASSWORD → 값 보이기)에서 읽는다.
# 넣은 뒤 deploy.sh dev(또는 Actions "배포" 다시 실행)가 값을 읽고, 백엔드 AdminSetup이 운영자 계정 하나를 맞춘다.
#
#   tools/dev-admin-password.sh status   # 바꾸지 않음: 운영자 계정 수, 비밀번호가 설정됐는지(예/아니오), 파라미터 이름이 있는지
#   tools/dev-admin-password.sh dev      # 없을 때만 임시 비밀번호를 만들어 넣음
#
# 더 필요한 권한(서버 IAM 역할, 넣는 동안만): ssm:PutParameter on parameter/charactermap/dev/ADMIN_PASSWORD
# (deploy/README.md "dev 운영자 계정"). 있는지 보기는 이미 있는 GetParameter 권한으로 한다.
set -euo pipefail
export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/snap/bin:$PATH"
REGION="${AWS_REGION:-ap-northeast-2}"
NAME=/charactermap/dev/ADMIN_PASSWORD
AWS="${AWS_CLI:-aws}"            # 시험에서 가짜 aws로 바꿔 끼운다
SECURE_TMP="${SECURE_TMP:-/dev/shm}"

if [[ "${1:-}" == status ]]; then
  cd "$(dirname "$0")/.."
  echo "--- charactermap_dev 운영자 계정 (비밀번호 해시는 출력하지 않고 있음/없음만)"
  docker compose exec -T postgres psql -U postgres -d charactermap_dev -v ON_ERROR_STOP=1 -qX -P footer=off -c \
    "SELECT id, username, email IS NOT NULL AS has_email, email_verified_at IS NOT NULL AS verified,
            password_hash IS NOT NULL AS has_password FROM account WHERE role = 'ADMIN' ORDER BY id"
  echo "--- Parameter Store 이름 (값은 읽지 않음)"
  "$AWS" ssm get-parameters-by-path --region "$REGION" --path /charactermap/dev/ \
    --query "Parameters[?starts_with(Name, '/charactermap/dev/ADMIN_')].[Name,Type]" --output text
  exit 0
fi
[[ "${1:-}" == dev ]] || { echo "dev만 돼요: tools/dev-admin-password.sh status | dev" >&2; exit 1; }

# 있는지만 본다: 복호화하지 않고(--with-decryption 없음) 이름만 받는다. 서버 역할에 이미 있는 GetParameter 권한으로 된다.
err="$(mktemp)"; trap 'rm -f "$err"' EXIT
if "$AWS" ssm get-parameter --region "$REGION" --name "$NAME" --query Parameter.Name --output text >/dev/null 2>"$err"; then
  echo "$NAME 가 이미 있어요. 바꾸지 않아요."
  exit 0
fi
grep -q ParameterNotFound "$err" || { echo "Parameter Store를 확인하지 못했어요 (권한·네트워크):" >&2; cat "$err" >&2; exit 1; }

# 메모리(tmpfs)에 잠깐 두고 file://로 넘긴다: 명령줄(ps)에 값이 보이지 않게.
tmp="$(mktemp -p "$SECURE_TMP" admin-pw.XXXXXX)"
trap 'shred -u "$tmp" 2>/dev/null || rm -f "$tmp"; rm -f "$err"' EXIT
chmod 600 "$tmp"
# 영문 대소문자·숫자 32자. deploy.sh가 작은따옴표를 막으니 기호는 쓰지 않는다.
# 정해진 길이의 난수를 끝까지 읽고 걸러서 자른다 (tr | head는 pipefail에서 SIGPIPE로 멈춤).
head -c 4096 /dev/urandom | LC_ALL=C tr -dc 'A-Za-z0-9' > "$tmp"
truncate -s 32 "$tmp"
[[ "$(wc -c < "$tmp")" == 32 ]] || { echo "비밀번호를 만들지 못했어요." >&2; exit 1; }
"$AWS" ssm put-parameter --region "$REGION" --name "$NAME" --type SecureString --no-overwrite \
  --value "file://$tmp" --description "dev 운영자 임시 비밀번호 (dev-admin-password.sh)" --query Version --output text >/dev/null
echo "$NAME 를 SecureString으로 넣었어요 (값은 출력하지 않아요). 다음: deploy.sh dev로 다시 배포."
