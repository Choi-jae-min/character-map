# 서버 배포 (EC2 + Docker Compose)

develop에 머지되면 GitHub Actions가 백엔드 이미지를 만들어 EC2의 **dev**에 올려요.
운영(main)은 로그인 기능이 머지된 뒤에 켜요.

```
GitHub Actions ──(이미지)──▶ ghcr.io ──▶ EC2
      └──(SSM Run Command: "deploy.sh dev")──▶ EC2  (22번 포트를 열 필요 없음)
                                        ├─ caddy        :443  HTTPS, dev 비밀번호 잠금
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
| `/charactermap/dev/BASIC_AUTH_USER` | String | dev 잠금 아이디 |
| `/charactermap/dev/BASIC_AUTH_PASSWORD` | SecureString | dev 잠금 비밀번호 |
| `/charactermap/prod/DB_PASSWORD` | SecureString | 운영 DB 비밀번호 (나중에) |
| `/charactermap/shared/PROD_HOST` | String | 운영 주소 (나중에) |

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

## 프론트 (Vercel)
프론트는 Vercel이 올리고, 화면에서 부르는 `/api/...` 요청은 Vercel이 EC2 dev 서버로 넘겨요 ([`frontend/vercel.json`](../frontend/vercel.json)).
같은 주소에서 오가는 요청이라 CORS 설정이 필요 없고, dev 잠금 창도 Vercel 주소에서 그대로 떠요.

1. [vercel.com](https://vercel.com)에 GitHub로 가입 → Add New → Project → `character-map` 저장소 Import
2. **Root Directory**를 `frontend`로 바꾸기 (나머지는 vercel.json이 정해요) → Deploy
3. Settings → Git에서 develop에 올라오는 것도 미리보기 주소로 배포돼요. 미리보기 주소는 Vercel 로그인한 본인만 볼 수 있어요
4. 운영(main)은 로그인 기능이 들어간 뒤 운영 서버 주소로 바꿔요

## 평소에
- develop에 머지 → 몇 분 뒤 `https://DEV_HOST` 에 반영
- Actions 탭에서 "백엔드 배포"를 직접 다시 돌릴 수도 있어요 (Run workflow)
- 서버에서 로그 보기: `cd /srv/character-map && docker compose logs -f backend-dev`

## 백업에서 되살리기
```
cd /srv/character-map
aws s3 cp s3://버킷/dev/2026-12-08.dump - | docker compose exec -T postgres pg_restore -U postgres -d charactermap_dev --clean --if-exists
```
