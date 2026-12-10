# 서버 배포 (EC2 + Docker Compose)

develop에 머지되면 GitHub Actions가 백엔드 이미지를 만들어 EC2의 **dev**에 올려요.
운영(main)은 로그인 기능이 머지된 뒤에 켜요.

```
GitHub Actions ──(백엔드·화면 이미지)──▶ ghcr.io ──▶ EC2
      └──(SSM Run Command: "deploy.sh dev")──▶ EC2  (22번 포트를 열 필요 없음)
                                        ├─ caddy        :443  HTTPS, /api·/ws → 백엔드 / 나머지 → 화면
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

## 입구 비밀번호(basic_auth) 없애기: dev 반영 절차

2026-12-10 결정으로 코드에서는 앞단 Caddy의 브라우저 비밀번호를 없앴어요 (`caddy/Caddyfile`, `deploy.sh`).
공개 관계도는 비회원도 보고, 볼 수 있는지·고칠 수 있는지는 백엔드가 요청마다 정해요 ([POLICY.md](../docs/POLICY.md) 5장).
**이 변경이 develop에 머지되면 다음 dev 배포에서 잠금이 풀려요.** 그래서 머지는 주인이 아래를 확인하고 정해요.

1. 먼저 확인할 것 (머지 전)
   - 같은 PR의 권한 시험이 CI에서 모두 통과 (`access/RoleMatrixTest`, `AccessTest`, `live/SocketTest`, `admin/*`).
   - dev DB에 남은 관계도를 지울지 정했는지 (아래 "dev 데이터 지우기"). 잠금이 풀리면 비공개가 아닌 관계도는 누구나 봐요.
2. 반영: develop에 머지 → "배포" 워크플로가 `deploy.sh dev`를 돌려요.
   - `deploy.sh`는 예전 잠금 파일 `env/caddy/dev-auth.caddy`를 지우고, Caddyfile은 더 이상 그 파일을 읽지 않아요.
   - Parameter Store의 `/charactermap/dev/BASIC_AUTH_USER`, `BASIC_AUTH_PASSWORD`는 **되돌릴 때 쓰도록 바로 지우지 않아요.** 확인이 끝나고 1주쯤 뒤에 지워요.
3. 확인 (비밀번호 없이, 내 컴퓨터에서)
   ```
   curl -s -o /dev/null -w '%{http_code}\n' https://DEV_HOST/            # 200 (예전: 401)
   curl -s https://DEV_HOST/api/auth/me                                  # {"user":null,...}
   curl -s -o /dev/null -w '%{http_code}\n' https://DEV_HOST/api/maps/<비공개 관계도 id>   # 404
   curl -s -o /dev/null -w '%{http_code}\n' -X POST https://DEV_HOST/api/maps/1/ops     # 401 또는 403 (CSRF)
   ```
   - 응답 머리글에 `WWW-Authenticate: Basic`이 없어야 해요 (`curl -sI https://DEV_HOST/`).
   - 브라우저 시크릿 창에서 홈과 공개 관계도가 비밀번호 창 없이 열리는지 봐요.
4. 되돌리기
   - 이 PR의 Caddy·deploy.sh 커밋을 `git revert`해서 develop에 올리면 다음 배포가 잠금 파일을 다시 만들고 Caddy가 다시 읽어요 (Parameter Store 값이 남아 있어야 해요).
   - 급할 때는 Actions에서 그 revert 커밋으로 "배포"를 다시 돌려요. 서버에 직접 들어가 고치지 않아요.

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
