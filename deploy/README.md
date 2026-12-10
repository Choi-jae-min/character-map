# 서버 배포 (EC2 + Docker Compose)

develop에 머지되면 GitHub Actions가 백엔드 이미지를 만들어 EC2의 **dev**에 올려요.
운영(main)은 로그인 기능이 머지된 뒤에 켜요.

```
GitHub Actions ──(백엔드·화면 이미지)──▶ ghcr.io ──▶ EC2
      └──(SSM Run Command: "deploy.sh dev")──▶ EC2  (22번 포트를 열 필요 없음)
                                        ├─ caddy        :443  HTTPS, dev 입구 잠금(기본), /api·/ws → 백엔드 / 나머지 → 화면
                                        ├─ web-dev      화면 (web-prod는 나중에)
                                        ├─ backend-dev  ← Parameter Store /charactermap/dev/
                                        ├─ backend-prod ← /charactermap/prod/ (나중에)
                                        └─ postgres     charactermap_dev / charactermap_prod
```

## 처음 한 번 해야 할 일 (쨈이 직접)

### 1. EC2 만들기
- 리전 서울(ap-northeast-2), Ubuntu 24.04 (**arm64**), **t4g.small**, 디스크 20GB gp3
- 보안 그룹: 22번은 내 IP만(직접 접속용), 80·443은 모두. 배포는 SSM으로 해서 22번을 GitHub에 열지 않아요
- 키 페어(.pem)를 만들어 내려받기 (내가 직접 접속할 때만 써요)
- 만든 뒤 **종료 방지(Termination protection)** 켜기
- 서버를 껐다 켜도 IP가 안 바뀌게 **탄력적 IP**를 붙이기. 공인 IPv4는 자동이든 탄력적이든 월 약 $3.6가 따로 붙어요

### 2. 서버 준비
```
scp -i 키.pem deploy/setup-server.sh ubuntu@서버IP:~
ssh -i 키.pem ubuntu@서버IP 'sudo bash setup-server.sh'
```

### 3. 백업용 S3 버킷
- 이름 예: `charactermap-backup-<아무숫자>`, 서울 리전, 퍼블릭 차단 그대로
- 수명 주기 규칙: 30일 지난 객체 삭제

### 4. 서버용 IAM 역할 (서버가 키 없이 Parameter Store·S3·SSM을 쓰게)
- IAM → 역할 만들기 → 신뢰할 엔터티 "EC2"
- AWS 관리형 정책 **AmazonSSMManagedInstanceCore** 추가 (SSM으로 배포 명령을 받게)
- 인라인 정책에 [`iam-policy.json`](iam-policy.json) 붙여넣기 (`BUCKET_NAME`을 3번 버킷 이름으로)
- EC2 → 작업 → 보안 → **IAM 역할 수정**으로 붙이기
- 몇 분 뒤 Systems Manager → 플릿 관리자(Fleet Manager)에 서버가 "온라인"으로 보이면 OK

### 4-1. GitHub Actions용 IAM 역할 (AWS 키 없이 배포 명령만 보내게)
- IAM → 자격 증명 공급자 → 추가: OpenID Connect, URL `https://token.actions.githubusercontent.com`, 대상 `sts.amazonaws.com`
- IAM → 역할 만들기 → "사용자 지정 신뢰 정책"에 [`github-deploy-trust.json`](github-deploy-trust.json) (`ACCOUNT_ID`를 내 AWS 계정 번호로)
- 인라인 정책에 [`github-deploy-policy.json`](github-deploy-policy.json) (`ACCOUNT_ID`, `INSTANCE_ID`를 바꿔서)
- 만든 역할의 ARN을 복사해 두기 (7번에서 씀)
- 참고: GitHub는 신원 값(sub)을 `repo:소유자@계정번호/저장소@저장소번호:...` 형식으로 보내요. 이름이 아니라 번호로 묶여서 이름이 바뀌어도 안전해요. 거절되면 CloudTrail의 `AssumeRoleWithWebIdentity` 이벤트에서 실제 값을 확인하세요

### 5. Parameter Store 값 (Systems Manager → 파라미터 스토어, 서울 리전)
비밀번호는 영문·숫자로 길게, 작은따옴표(`'`)는 빼 주세요.

| 이름 | 유형 | 예시 |
|---|---|---|
| `/charactermap/shared/POSTGRES_PASSWORD` | SecureString | Postgres 관리자 비밀번호 |
| `/charactermap/shared/DEV_HOST` | String | `13-125-1-2.sslip.io` (IP의 점을 -로) 또는 내 도메인 |
| `/charactermap/shared/BACKUP_BUCKET` | String | 3번 버킷 이름 |
| `/charactermap/dev/DB_PASSWORD` | SecureString | dev DB 비밀번호 |
| `/charactermap/dev/BASIC_AUTH_USER` | String | dev 입구 잠금 아이디 (잠금이 기본이라 꼭 있어야 해요) |
| `/charactermap/dev/BASIC_AUTH_PASSWORD` | SecureString | dev 입구 잠금 비밀번호 |
| `/charactermap/dev/DEV_ENTRANCE` | String | **없음(기본) = 잠금.** 정확히 `open`일 때만 입구를 풀어요. 마지막 단계에서 주인이 넣어요 (아래 "dev 입구 풀기") |
| `/charactermap/prod/DB_PASSWORD` | SecureString | 운영 DB 비밀번호 (나중에) |
| `/charactermap/shared/PROD_HOST` | String | 운영 주소 (나중에) |
| `/charactermap/{env}/ADMIN_USERNAME` | String | 운영자 아이디 (영문 소문자·숫자·밑줄 4~20자) |
| `/charactermap/{env}/ADMIN_PASSWORD` | SecureString | 운영자 비밀번호 (8~64자) |
| `/charactermap/{env}/ADMIN_EMAIL` | String | 운영자 이메일 |
| `/charactermap/{env}/APP_BASE_URL` | String | 메일 링크 앞부분, 예: `https://13-125-1-2.sslip.io` |
| `/charactermap/{env}/MAIL_PROVIDER` | String | `log`(기본, 보내지 않음) 또는 `ses`. **도메인·발신 주소·SES 샌드박스 해제 전에는 `log`로 둬요** |
| `/charactermap/{env}/MAIL_FROM` | String | 발신 주소 (SES에서 인증한 주소, **미정**) |
| `/charactermap/{env}/MAIL_REGION` | String | SES 리전 (기본 `ap-northeast-2`) |

`/charactermap/{env}/` 아래 값은 `deploy.sh`가 모두 읽어 백엔드 환경 변수로 넣어요. 새 값을 넣을 때 코드를 고칠 필요는 없어요.

메일(SES)을 켜려면 (공개 배포 전, **아직 안 함**):
1. 도메인을 정하고 SES에서 도메인 인증(DKIM)
2. SES 샌드박스 해제 신청 (해제 전에는 인증한 주소로만 보낼 수 있어요)
3. 서버 IAM 역할에 [`iam-policy.json`](iam-policy.json)의 `SesSend` 권한(`SES_IDENTITY_ARN`을 바꿔서)
4. `MAIL_PROVIDER=ses`, `MAIL_FROM` 넣고 다시 배포

### 6. EBS 스냅샷 자동화
EC2 → 수명 주기 관리자(Data Lifecycle Manager) → 정책 만들기 → 이 서버 볼륨, 매일 1회, 7개 보관

### 7. GitHub 설정
저장소 Settings → Secrets and variables → Actions → **Variables** 탭에 추가 (비밀이 아니라서 Variables)
- `AWS_DEPLOY_ROLE_ARN`: 4-1번 역할 ARN
- `EC2_INSTANCE_ID`: 서버 인스턴스 ID (`i-0abc...`)

Settings → Environments 에 `dev`, `prod`를 만들고, `prod`에는 "Required reviewers"로 나를 넣으면 운영 배포 전에 승인을 받아요.

### 8. 첫 배포 뒤 이미지 공개로 바꾸기
첫 배포 때 이미지가 ghcr.io에 처음 올라가는데, 처음엔 비공개라서 서버가 못 받아 실패해요.
GitHub 내 프로필 → Packages → `character-map-backend` → Package settings → Change visibility → **Public**.
그다음 Actions에서 "백엔드 배포"를 다시 실행하면 돼요. (저장소가 공개라 이미지도 공개해도 괜찮아요. 비밀번호는 이미지에 없어요)

## dev 입구 풀기 (basic_auth): 마지막 단계

dev 입구(Caddy basic_auth)는 **기본으로 잠겨 있어요.** 이 PR을 develop에 합쳐도 잠금은 그대로예요.
`deploy.sh dev`가 [`dev-entrance.sh`](dev-entrance.sh)를 불러 `env/caddy/dev-auth.caddy`를 만들고, Caddyfile이 그 파일을 읽어요.
- Parameter Store `/charactermap/dev/DEV_ENTRANCE`가 **없거나 `open`이 아닌 값이면 잠금**이에요 (오타도 잠금).
- 정확히 `open`일 때만 빈 조각을 써서 풀어요. 풀린 뒤에도 볼 수 있는지·고칠 수 있는지는 백엔드가 요청마다 정해요 ([POLICY.md](../docs/POLICY.md) 5장).
- 잠금에는 `/charactermap/dev/BASIC_AUTH_USER`, `BASIC_AUTH_PASSWORD`가 꼭 있어야 해요. 없으면 배포가 멈춰요 (잠금 없이 열리지 않게).

순서 (앞 단계가 끝나야 다음으로, 모두 잠금이 켜진 채로):
1. 이 PR을 develop에 합침 → 배포가 V6(`admin_removal`)·V7(삭제 범위)·V8(작품 주인)·V9(관계도마다 작품) 표 이전을 적용. 입구는 **잠긴 채**.
2. 준비한 도구 실행: 아래 "dev 데이터 지우기"(`preview` → `backup` → `run --yes-delete-dev-maps`), "dev 운영자 계정"(비밀번호 넣기).
3. 데이터 정리 확인: `preview`가 관계도 0개, 예전에 "신고로 내림"된 관계도도 함께 지워졌는지(`hidden_at`이 있는 행이 남지 않음). 숨겨진 예전 내용을 SQL로 공개로 바꾸지 않아요.
4. 운영자 확인: 잠금 비밀번호로 들어가 `/admin/login`에 운영자로 로그인 → 관계도는 읽기만, 고치기는 403인지 봐요.
5. **풀기 (주인이 직접, 명시적으로):**
   ```
   aws ssm put-parameter --region ap-northeast-2 --name /charactermap/dev/DEV_ENTRANCE --type String --value open
   ```
   그다음 Actions에서 "배포"를 다시 돌리면(`workflow_dispatch`) `deploy.sh dev`가 `dev 입구: 열림 (DEV_ENTRANCE=open)`을 출력해요.
6. 확인 (비밀번호 없이, 내 컴퓨터에서)
   ```
   curl -s -o /dev/null -w '%{http_code}\n' https://DEV_HOST/            # 200 (잠금일 때: 401)
   curl -s https://DEV_HOST/api/auth/me                                  # {"user":null,...}
   curl -s -o /dev/null -w '%{http_code}\n' https://DEV_HOST/api/maps/<비공개 관계도 id>   # 404
   curl -s -o /dev/null -w '%{http_code}\n' -X POST https://DEV_HOST/api/maps/1/ops     # 401 또는 403 (CSRF)
   ```
   - 응답 머리글에 `WWW-Authenticate: Basic`이 없어야 해요 (`curl -sI https://DEV_HOST/`).

다시 잠그기: `aws ssm delete-parameter --region ap-northeast-2 --name /charactermap/dev/DEV_ENTRANCE` 후 "배포"를 다시 돌려요.
`BASIC_AUTH_*` 값은 다시 잠글 때 쓰므로 지우지 않아요. 서버에 직접 들어가 Caddy 파일을 고치지 않아요.
이 작업(풀기)은 이 PR에서 하지 않았어요.

## dev 데이터 지우기 (관계도·작품 전부, 2026-12-10 주인 승인)

대상은 **dev 사이트(`DEV_HOST`, sslip.io 주소) · `backend-dev` · DB `charactermap_dev`뿐**이에요. 운영(prod)과 다른 환경은 빼요.
지우는 것: 모든 관계도와 작품, 그리고 딸린 시점·인물 카드(사진 포함)·카드 소속·관계·소속·공동작업자·초대·연산 기록(`map_op`).
남기는 것: 계정·로그인 토큰, 운영자 기록(`admin_log`, `admin_removal`). **계정 지우기는 승인되지 않았어요.**

도구: [`tools/dev-remove-maps.sh`](tools/dev-remove-maps.sh) (+ 같은 폴더의 `.sql` 두 개). 서버가 켜질 때 자동으로 지우는 길이나 DB 전체를 비우는 길은 없어요.
시험: `backend/.../deploy/DevRemoveMapsSqlTest`(Postgres 16에서 SQL을 그대로 돌림), 내 컴퓨터 Docker로 미리보기·백업·지우기·되살리기를 한 번 돌려 봤어요.

### 먼저 (안 하면 도구가 멈춰요)
1. 이 PR이 develop에 머지되고 dev에 배포돼 있어야 해요. 도구는 DB에 V6 이전 파일이 적용됐는지로 확인해요.
   - 이유: 예전 백엔드 이미지는 **빈 DB를 보면 예시 관계도를 다시 넣어요.** 새 이미지는 dev·운영에서 예시를 넣지 않아요(`app.sample-data=false`).
2. 필요한 접근 (최소): AWS 콘솔에서 **Systems Manager → Run Command**를 이 EC2에 보낼 수 있는 사람 하나. IAM을 바꿀 필요는 없어요.
   - 우리(에이전트) 컴퓨터에는 AWS CLI·자격 증명이 없고, dev는 GitHub Actions의 SSM으로만 닿아요. 자동으로 돌리는 워크플로는 만들지 않았어요.

### 순서 (Run Command → 문서 `AWS-RunShellScript` → 대상 인스턴스 → 명령)
각 단계의 명령 칸에 아래 한 줄씩 넣고, 결과(출력)를 확인한 뒤 다음으로 가요.

1. 미리보기 (아무것도 바꾸지 않음)
   ```
   sudo -u ubuntu -H bash -c 'cd /srv/character-map && tools/dev-remove-maps.sh preview'
   ```
   예상 출력: `host=<DEV_HOST>`, `db=charactermap_dev`, `map_ids=1,2,…`, `work_ids=…`, 그리고 표마다 지울 줄 수(`map | 3` …)와 남기는 줄 수(`keep:account | …`).
   마지막 줄 `미리보기: removal/preview-<때>.txt` 의 파일 이름을 적어 둬요. 번호와 숫자를 주인이 확인해요.
2. 백업 (되살릴 수 있는지까지 확인)
   ```
   sudo -u ubuntu -H bash -c 'cd /srv/character-map && tools/dev-remove-maps.sh backup'
   ```
   예상 출력: `백업: backups/dev-before-removal-<때>.dump (… 바이트), pg_restore --list 확인 끝`. sha256도 옆에 남겨요.
   - 서버 디스크 말고 한 벌 더 두려면: `aws s3 cp backups/dev-before-removal-<때>.dump s3://<BACKUP_BUCKET>/dev/` (서버 역할에 이미 S3 PutObject 권한이 있어요).
3. 지우기 (미리보기에 적힌 번호만, 한 트랜잭션)
   ```
   sudo -u ubuntu -H bash -c 'cd /srv/character-map && tools/dev-remove-maps.sh run --preview removal/preview-<때>.txt --backup backups/dev-before-removal-<때>.dump --host <DEV_HOST> --yes-delete-dev-maps'
   ```
   - 멈추는 경우: `prod`가 들어간 값, `DEV_HOST`가 없거나 `PROD_HOST`와 같음, DB가 `charactermap_dev`가 아님, V6 전, `--host`가 다름,
     백업이 미리보기보다 먼저거나 바뀌었거나(sha256) `pg_restore --list`가 실패, `--yes-delete-dev-maps` 없음.
   - 미리보기 뒤에 새로 생긴 관계도는 지우지 않고 "주의"로 알려 줘요.
   - 예상 출력: "지우기 전" 표와 "지운 뒤" 표. 지운 뒤에는 `map`부터 `work`까지 모두 0, `keep:` 줄은 그대로예요. 기록은 `removal/run-<때>.txt`.
4. 확인: 시크릿 창으로 `https://<DEV_HOST>/` 홈의 "작품 둘러보기"가 비어 있는지, 백엔드를 다시 켜도(`docker compose restart backend-dev`) 예시 관계도가 생기지 않는지 봐요.

### 되돌리기
```
sudo -u ubuntu -H bash -c 'cd /srv/character-map && docker compose stop backend-dev && docker compose exec -T postgres pg_restore -U postgres -d charactermap_dev --clean --if-exists < backups/dev-before-removal-<때>.dump && docker compose start backend-dev'
```
- 백업한 때의 DB로 통째로 돌아가요. 백업 뒤에 생긴 계정·관계도·운영자 기록도 함께 사라지니, 되돌리기는 지운 직후에만 해요.
- 내 컴퓨터에서 같은 명령으로 되살린 뒤 관계도·사진·`admin_removal` 줄 수와 덧붙이기만 트리거가 돌아온 것을 확인했어요.

## dev 운영자 계정 (하나만, 임시 비밀번호는 Parameter Store에만)

- 운영자 계정은 백엔드가 켜질 때 `AdminSetup`이 **처음 한 번만** 만들어요. 몇 번을 켜도 운영자는 하나예요: 운영자 계정이 없으면 하나 만들고, 있지만 비밀번호가 아직 없으면(V2가 만든 id 1) 그때만 채워요. 다른 회원의 아이디·이메일은 가로채지 않아요.
- **이미 비밀번호가 있는 운영자 계정은 재시작·배포·백업 되살리기에서 건드리지 않아요.** 저장된 해시가 그대로라서, 운영자가 "비밀번호 찾기"로 새로 정한 비밀번호가 다음 배포 뒤에도 남아요. 환경 변수 값으로 다시 맞추는 건 아래 "운영자 비밀번호 바꾸기"뿐이에요.
- 값은 `/charactermap/dev/ADMIN_USERNAME`(String), `ADMIN_EMAIL`(String), `ADMIN_PASSWORD`(**SecureString**)에서 와요. `deploy.sh`가 읽어 서버의 `env/dev.env`(권한 600)에 두고 백엔드 환경 변수로 넘겨요.
  비밀번호는 저장소·PR·로그·메일·채팅 어디에도 쓰지 않아요. 백엔드는 해시만 DB에 둬요.
- 운영자는 **운영자 전용 입구 `/admin/login`** 으로만 들어와요 (회원 로그인 `/login`으로는 못 들어옴).

### 순서 (Run Command, 위와 같은 방법)
1. 지금 상태 보기 (바꾸지 않음, 비밀번호 값은 읽지 않음)
   ```
   sudo -u ubuntu -H bash -c 'cd /srv/character-map && tools/dev-admin-password.sh status'
   ```
   예상 출력: 운영자 계정 줄(`id | username | has_email | verified | has_password`)과 `/charactermap/dev/ADMIN_*` 파라미터 이름·유형.
   - `ADMIN_USERNAME`, `ADMIN_EMAIL`이 없으면 주인이 콘솔에서 String으로 넣어요 (비밀이 아님. 아이디는 영문 소문자·숫자·밑줄 4~20자).
2. 임시 비밀번호 넣기 (이미 있으면 아무것도 안 함)
   - 필요한 권한: 서버 IAM 역할에 **이 단계 동안만** 아래 인라인 정책을 붙였다가 끝나면 떼요. 있는지 보기는 이미 있는 `GetParameter` 권한으로 해요.
     ```json
     {"Version":"2012-10-17","Statement":[{"Effect":"Allow","Action":"ssm:PutParameter",
       "Resource":"arn:aws:ssm:ap-northeast-2:ACCOUNT_ID:parameter/charactermap/dev/ADMIN_PASSWORD"}]}
     ```
     (기본 키 `aws/ssm`을 쓰면 KMS 권한을 따로 줄 필요는 없어요. 고객 관리 키라면 `kms:Encrypt`도 필요해요.)
   ```
   sudo -u ubuntu -H bash -c 'cd /srv/character-map && tools/dev-admin-password.sh dev'
   ```
   예상 출력: `/charactermap/dev/ADMIN_PASSWORD 를 SecureString으로 넣었어요 (값은 출력하지 않아요)…` 또는 `… 가 이미 있어요. 바꾸지 않아요.`
   - 서버에서 영문·숫자 32자를 만들어 메모리(`/dev/shm`)의 임시 파일을 `file://`로 넘기고 바로 지워요. 명령줄·출력·Run Command 기록에 값이 남지 않아요.
3. 반영: GitHub Actions에서 "배포"를 develop으로 다시 실행(Run workflow)하거나 Run Command로 `sudo -u ubuntu -H /srv/character-map/deploy.sh dev`.
4. 주인이 콘솔 **Systems Manager → 파라미터 스토어 → `/charactermap/dev/ADMIN_PASSWORD` → 값 보이기**로 읽고 `https://<DEV_HOST>/admin/login`에서 로그인해요.
   1번 `status`를 다시 돌리면 `has_password | t`, `verified | t`, 운영자 줄이 하나예요.
   - 1번에서 이미 `has_password | t`였다면 배포만으로는 새 값이 들어가지 않아요. 아래 "운영자 비밀번호 바꾸기"를 한 번 돌려요.

### 운영자 비밀번호 바꾸기 (명시적, 한 번 실행)
서버가 켜질 때는 절대 바꾸지 않아요. 바꿀 때만 백엔드를 `--rotate-admin-password` 인자로 **따로 한 번** 실행해요. 그 실행은 운영자 계정의 비밀번호만 `ADMIN_PASSWORD` 값으로 바꾸고 바로 끝나요(아이디·이메일은 그대로). 돌고 있는 백엔드는 그대로예요.
```
sudo -u ubuntu -H bash -c 'cd /srv/character-map && docker compose --profile dev run --rm --no-deps backend-dev --rotate-admin-password'
```
예상 출력: `운영자 비밀번호를 바꿨어요: <아이디>` 후 종료 코드 0. 값이 없거나 8~64자가 아니면 바꾸지 않고 종료 코드 1.
바뀐 비밀번호는 그 뒤 재시작해도 유지돼요. 이 PR에서 실행하지 않았어요.

### 되돌리기
- 비밀번호를 바꾸려면 콘솔에서 그 SecureString 값을 고친 뒤 "운영자 비밀번호 바꾸기"를 돌려요. 다시 배포하는 것만으로는 바뀌지 않아요.
- 운영자 로그인을 막으려면 콘솔에서 값을 새 임의 값으로 바꾼 뒤 "운영자 비밀번호 바꾸기"를 돌리고, 그 값은 아무에게도 알리지 않아요.

## DB 표 바꾸기 (Flyway)

- 백엔드가 켜질 때 Flyway가 `db/migration/postgresql/`의 새 이전 파일을 돌려요. Hibernate는 `validate`로 확인만 해요.
- Flyway 전에 만든 dev DB는 처음 켤 때 V1(그때 표 그대로)로 baseline을 잡고 V2부터 돌려요. 운영 DB는 비어 있어서 V1부터 돌려요.
- `deploy.sh`는 새 백엔드로 바꾸기 **직전에** `pg_dump`를 서버의 `backups/`에 남겨요(최근 5개). 이전이 잘못되면:
  ```
  docker compose stop backend-dev
  docker compose exec -T postgres pg_restore -U postgres -d charactermap_dev --clean < backups/dev-날짜.dump
  # 예전 이미지 태그로 되돌린 뒤 다시 켜기
  ```
- 이전 파일은 한 번 머지되면 고치지 않아요(Flyway가 checksum으로 막아요). 바꿀 게 있으면 새 번호 파일을 더해요.

## 프론트
프론트도 같은 서버에서 떠요. Actions가 `npm run build` 결과를 작은 Caddy 이미지(`character-map-web`)에 담고,
앞단 Caddy가 `/api/...`와 실시간 연결 `/ws/...`(WebSocket)는 백엔드로, 나머지는 화면으로 넘겨요. 주소가 하나라 CORS 설정이 필요 없어요.
나중에 프론트만 떼어내고 싶으면(Vercel, S3+CloudFront 등) 앞단 `caddy/Caddyfile`의 `handle` 부분만 바꾸면 돼요.

**첫 배포 뒤 한 번**: Packages에서 `character-map-web`도 **Public**으로 바꿔 주세요 (백엔드 이미지와 같은 이유).

## 평소에
- develop에 머지 → 몇 분 뒤 `https://DEV_HOST` 에 화면·API 모두 반영
- Actions 탭에서 "배포"를 직접 다시 돌릴 수도 있어요 (Run workflow)
- 서버에서 로그 보기: `cd /srv/character-map && docker compose logs -f backend-dev`

## 백업에서 되살리기
```
cd /srv/character-map
aws s3 cp s3://버킷/dev/2026-12-08.dump - | docker compose exec -T postgres pg_restore -U postgres -d charactermap_dev --clean --if-exists
```
