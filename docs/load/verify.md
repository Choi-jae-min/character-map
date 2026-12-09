# 최종 검증 (PR #15~#19 머지 판단 자료)

2026-12-09, 브랜치 `signup/5-realtime`(#19)에서 했어요. 머지·배포는 하지 않았고, 운영·dev 서버와 DB, 유료 자원은 건드리지 않았어요. 측정은 모두 내 컴퓨터(Windows Docker Desktop, x86 16코어)에서 했어요.

## 한눈에

| 항목 | 결과 |
|---|---|
| 1. 호스트 메모리 | 결론을 **조건부**로 바꿨어요. 호스트 구성 전체(컨테이너 6개, 상한은 deploy/compose.yaml 그대로)를 띄워 쟀어요. 컨테이너 합계는 가장 나쁜 경우 **1234MiB**였어요. OS 몫, 스왑, ARM CPU는 재지 못했어요. |
| 2. 사진 조회 | 사진 한 장을 줄 때 그 시점의 카드를 모두(사진 bytea 포함) 읽고 있었어요. SQL 로그와 시험으로 확인했고, **사진 칸만 읽는 쿼리로 고쳤어요(#19)**. 시점 보기(`GET /api/snapshots/{id}`)는 아직 모든 카드 사진을 읽어요 → 남은 위험이에요. |
| 3. 통합 순서 | 앞 단계 결함을 #18에서만 고친 곳이 2개예요. 그 밖에 중간 단계만 머지하면 dev가 쓸 수 없게 되는 경우도 있어요(#17). develop 머지는 dev 자동 배포와 Flyway 이전을 일으켜요. **모두 쌓은 뒤 develop에 한 번에 머지하기**를 권해요. |
| 4. 검증 증거표 | 빠진 필수 검증 4개를 시험으로 채웠어요: 소켓 운영자 역할, 소켓 세션 만료, 공개 철회와 캐시, 500개 넘는 재접속. 스포일러 확인 창과 화면 드래그는 수동 확인 기록만 있어요(자동 시험 없음). |
| 5. PNG와 공개 사진 | 화면에서는 공개 사진을 누구나 봐요. PNG 파일에 사진을 넣는 것은 멤버만 할 수 있고, 기본은 꺼져 있어요. 서버의 사진 권한은 그대로예요. |

## 고친 PR과 CI

| PR | 바꾼 것 | 시험 |
|---|---|---|
| #19 | `CardService.photo`가 `SnapshotRepository.photoOf`(사진 칸 3개만 고르는 JPQL)를 써요 | `PhotoReadTest.photoReadsOnlyThatCard` (고치기 전에는 실패: 카드 엔티티 11개를 읽음) |
| #19 | 시험 추가: `SocketTest.adminWhoIsNotMemberCannotConnect`, `SocketTest.expiredSessionIsCutOff`, `AccessTest.withdrawingPublicStopsPhotoAndCache`, `OpTest.tooManyMissedOpsAskForReload` | 앞 단계 코드로 통과해요. 시험만 늘었어요 |
| #19 | 문서: 이 파일, `docs/load/README.md`(메모리 결론 조건부, seed 해시 `{bcrypt}` 접두어), 호스트 측정 파일 `docs/load/host.compose.yaml`, `docs/load/host/` | - |

- 로컬: `cd backend && ./gradlew test` → **85개 통과**, 실패 0, 건너뜀 0 (전에는 80개. Testcontainers Postgres 시험 포함)
- CI (#19, 커밋 `8da795b`): 백엔드 빌드·테스트 통과(1분 30초), 프론트 빌드 통과 — [실행 48240321798](https://github.com/Choi-jae-min/character-map/actions/runs/48240321798)
- #15~#18은 고치지 않았어요. 3절의 권고(한 번에 머지)를 따르면 옮길 필요가 없어요.

---

## 1. 호스트 메모리

### 측정 환경과 실제 환경

| 항목 | 앞서 한 측정 (README) | 이번 측정 | 실제 호스트 (t4g.small) |
|---|---|---|---|
| 띄운 것 | 백엔드 컨테이너 1개 (`-m 640m --cpus 2`) | deploy/compose.yaml 전체: backend-dev·backend-prod(640m씩), postgres(384m), caddy(128m), web-dev·web-prod(64m씩). 상한 합계 1920MiB | 같은 6개 + OS |
| 전체 메모리 | Docker Desktop VM 32GB | 같음. **호스트 전체 2GiB 상한은 걸지 못했어요** | 2GiB (커널이 쓰고 남는 MemTotal은 약 1.9GiB) |
| OS 몫 | 안 잼 | **안 잼** (Docker Desktop VM은 실제 서버와 달라요) | Ubuntu, dockerd·containerd, snapd, SSM 에이전트 |
| 스왑 | VM 스왑 | VM 스왑. `memswap_limit`이 없어 컨테이너마다 상한만큼 더 스왑을 쓸 수 있어요 (운영도 같아요) | `/swapfile` 2GB (setup-server.sh) |
| CPU | x86, 백엔드 2코어 상한 | x86 16코어. compose에 CPU 상한이 없어 상한 없이 쟀어요(사진 전후 비교만 2코어) | Graviton 2 vCPU를 모두가 나눠 씀, CPU 크레딧 |
| 앞단 | 없음 | 공개 보기는 Caddy를 거쳤어요. 실시간 편집은 백엔드에 바로 붙었어요 (Caddy가 `X-Forwarded-For`를 다시 써서 IP마다 걸린 로그인 제한에 걸리기 때문) | Caddy + HTTPS |
| 이미지 | x86 | x86, 이 브랜치(사진 고침 포함) | arm64 |
| 데이터 | seed.sql | seed.sql을 dev·prod 두 DB에 모두 | 실제 데이터 |

### 결과 (docker stats를 계속 읽은 최대값, MiB)

| 경우 | backend-prod | backend-dev | postgres | caddy | web 2개 | **합계 최대** |
|---|---|---|---|---|---|---|
| 가만히 (모두 켜 둠) | 293 | 278 | 81 | 13 | 23 | **688** |
| 운영만 부하: 편집 100연결 + 공개 보기 50명, 60초 | 517 | 289 | 94 | 58 | 22 | **970** |
| 둘 다 부하 (가장 나쁜 경우): dev·운영에 각각 편집 100 + 공개 보기 50 | 524 | 498 | 112 | 88 | 21 | **1234** |

- 실패는 모든 경우 0이었어요. 둘 다 부하일 때 저장 p95는 436ms(dev)·463ms(운영)로, 운영만 부하일 때(210ms)보다 늘었어요. CPU를 둘이 나눠 쓰기 때문이에요.
- 백엔드 하나는 640m 상한 안에서 520MiB 언저리까지 올라갔어요 (힙 상한은 60%인 384MiB, 나머지는 메타스페이스·스레드·버퍼).

### 결론: 조건부

- 컨테이너만 보면 가장 나쁜 경우 1234MiB예요. OS 몫을 보통 250~400MiB로 잡으면 **1.5~1.6GiB**여서 2GiB 안에 들어와요. 다만 **OS 몫은 추정이고 재지 않았어요.**
- 상한 합계(1920MiB)와 OS 몫을 더하면 2GiB를 넘어요. 백엔드 둘이 상한 가까이 커지면 스왑을 써요. 그래서 "t4g.small로 충분"은 아래 조건을 붙인 결론이에요.
- **조건** (서버에서 읽기만 하는 확인이라 사용자가 하면 돼요):
  1. 배포 뒤 서버에서 `free -m`과 `docker stats --no-stream`을 보고, 가만히 있을 때 used가 **1.1GiB 아래**인지 (컨테이너 688MiB + OS 몫)
  2. 쓰는 동안 `free -m`의 swap used가 거의 0으로 머무는지 (`vmstat 5`의 si/so가 0)
  3. 둘 중 하나라도 어긋나면 t4g.medium(서울 $0.0416/시간 ≈ 월 $30.37, +$15.18) 또는 dev를 다른 곳으로 옮기기
- 재지 못한 것: OS 몫, 서버 스왑 동작, Graviton CPU와 CPU 크레딧, HTTPS(TLS) 몫.

### 다시 재는 법

```bash
docker build -t cm-backend:verify backend      # 먼저 ./gradlew bootJar
(cd frontend && npm run build) && docker build -t cm-web:verify frontend
docker compose -p cm-host -f deploy/compose.yaml -f docs/load/host.compose.yaml --profile prod up -d
# 두 DB에 seed (해시 앞에 {bcrypt}를 붙여요)
docker compose -p cm-host -f deploy/compose.yaml -f docs/load/host.compose.yaml exec -T postgres \
  psql -U postgres -d charactermap_prod -v hash='{bcrypt}$2a$10$…' < docs/load/seed.sql
# 같은 네트워크(cm-host_default)에서 k6: 편집은 http://backend-prod:8080 (ORIGIN=http://localhost:18081), 공개 보기는 http://caddy:8081
docker compose -p cm-host -f deploy/compose.yaml -f docs/load/host.compose.yaml --profile prod down -v
```

---

## 2. 사진 조회

### 무엇을 읽고 있었나

- 코드: `CardController.photo` → `CardService.photo` → `snapshots.getOrThrow(id).findCard(name)`. `findCard`는 `Snapshot.cards`(그 시점의 카드 목록)를 모두 읽고 이름으로 고르기만 해요.
- `CharacterCard.photo`에 `@Basic(fetch = LAZY)`가 붙어 있지만, build.gradle에 Hibernate 바이트코드 보강(enhancement)이 없어서 **듣지 않아요.** 그래서 카드를 읽을 때마다 사진 bytea도 같이 읽어요.
- SQL 로그 (고치기 전, 사진 한 장 요청):

```
select s1_0.map_id from snapshot s1_0 where s1_0.id=?
select rm1_0.id, … from map rm1_0 where rm1_0.id=?
select s1_0.id, … from snapshot s1_0 where s1_0.id=?
select c1_0.snapshot_id,c1_0.id,…,c1_0.photo,c1_0.photo_type,c1_0.photo_version,… from character_card c1_0 where c1_0.snapshot_id=?
```

- Hibernate 통계: 카드 11장(사진 30KB × 10 + 1장)이 있는 시점에서 사진 한 장을 달라고 하면 **카드 엔티티 11개를 읽었어요** (`PhotoReadTest`, 고치기 전 실패 메시지 `expected: 0L but was: 11L`).

### 크기 상한

| 무엇 | 값 | 어디 |
|---|---|---|
| 사진 한 장 (서버) | 2,000,000바이트 | `OpService.MAX_PHOTO_BYTES` |
| 사진 한 장 (화면) | 긴 쪽 320px JPEG, 품질 0.85로 줄여 올림 (보통 수십 KB) | `frontend/src/App.tsx` `shrink` |
| 시점 하나의 카드 수 | **상한 없음** | 찾지 못함 |
| 시점 하나의 사진 합계 | **상한 없음** (카드 수 × 2MB). 화면으로만 올리면 카드 10장 ≈ 0.3MB | - |
| 요청 본문 | 서버·Caddy 모두 따로 상한 없음. 2MB 확인은 본문을 다 읽은 뒤에 해요 | `CardController.savePhoto` |

### 판단

- **고치기 전 상태는 공개를 막는 문제였어요.** 화면으로 올린 작은 사진만 있으면 느릴 뿐이지만, 멤버가 API로 2MB 사진을 카드 여러 장에 올리면 비회원의 사진 요청 하나마다 (카드 수 × 2MB)를 힙(384MiB)에 올려요. 공개 관계도는 누구나 부를 수 있어서, 동시 요청 몇 개로 백엔드 메모리가 넘칠 수 있어요.
- 수정이 작고 안전해서 고쳤어요: 사진 칸만 고르는 쿼리 (`where snapshot_id = ? and name = ? and photo is not null`, `(snapshot_id, name)` 유일 제약의 인덱스를 써요). 고친 뒤 SQL:

```
select cc1_0.photo,cc1_0.photo_type,cc1_0.photo_version from character_card cc1_0 where cc1_0.snapshot_id=? and cc1_0.name=? and cc1_0.photo is not null
```

- 권한 확인 순서는 그대로예요 (`guard.readSnapshot`이 먼저, 없는 시점·볼 수 없는 시점은 404). AccessTest·ShareTest의 사진 시험이 모두 통과해요.

### 다시 잰 결과 (공개 보기, 백엔드 `--cpus 2`, 640m, 30초, 같은 DB·같은 시간에 이미지만 바꿈)

| | 동시 20명 보기/초 | p95 | 메모리 최대 | 동시 50명 보기/초 | p95 | 메모리 최대 |
|---|---|---|---|---|---|---|
| 고치기 전 | 41.8 | 204ms | 420MiB | 65.0 | 377ms | 467MiB |
| 고친 뒤 | 48.1 | 197ms | 365MiB | 74.5 | 300ms | 395MiB |

- 보기 한 번 = 확인 창 + 관계도 + 시점 + 사진 10장(30KB씩). 실패는 모두 0.
- 앞서 README에 적은 "초당 약 10번 보기"는 오늘 같은 조건에서 다시 나오지 않았어요(고치기 전 이미지로도 41.8). 그때의 Docker Desktop 상태 차이로 보이지만 원인은 확인하지 못했어요. 그래서 비교는 이 표의 같은 날 같은 조건 숫자로만 해 주세요.

### 남은 위험

- **시점 보기 `GET /api/snapshots/{id}`는 여전히 모든 카드를 사진 bytea와 함께 읽어요** (`SnapshotService` → `s.getCards()`). 응답에는 사진 번호만 나가지만 DB에서는 다 읽어요. 위의 큰 사진 경우와 같은 위험이 이 경로에 남아 있어요.
- 고치는 길은 둘이에요. 둘 다 이번 범위보다 커서 하지 않았어요.
  1. 사진을 `card_photo` 표로 떼기 (Flyway V6, 데이터 옮기기)
  2. Hibernate 바이트코드 보강 플러그인을 켜서 `@Basic(LAZY)`가 듣게 하기 (모든 엔티티에 영향)
- 공개 전에 할 수 있는 작은 대책: 서버 사진 상한을 2MB에서 화면이 만드는 크기에 맞게 낮추기(예: 300KB). 한 줄 수정이지만 정책 값이라 사용자가 정해 주세요 (아래 "결정할 것").
- 요청 본문 상한이 없어요. Caddy `request_body { max_size 3MB }` 같은 상한을 권해요 (배포 설정 변경이라 이번에는 하지 않았어요).

---

## 3. 통합 순서

### 앞 단계 결함을 뒤 PR에서만 고친 곳

| 결함 | 생긴 곳 | 고친 곳 | 중간 단계만 머지하면 |
|---|---|---|---|
| `GET /api/works`가 모든 관계도(비공개 포함)의 `mapId`와 가장 최근 시점 이름(`latestSnapshot`)을 내보냄 | #16 (그때는 로그인이 없어 의미 없음), #17부터 비공개가 생기면서 노출 | #18 (`mapCount`만, 전체 공개만 셈) | #17까지만 머지하면 로그인 없이도 비공개 관계도의 시점 이름(스포일러가 될 수 있음)과 번호가 보여요. 내용·사진은 404로 막혀요 |
| `PATCH /api/snapshots/{id}`에 `clearEpisode`를 빼면 400 (Jackson 3가 빠진 `boolean`을 거절) | #16 | #18 (`Boolean`) | API를 바로 부르는 쪽만 400. 화면은 늘 보내서 겉으로는 안 보여요 |

#19 안에서 생기고 #19 안에서 고친 것(연산 seq 겹침)과 이번 사진 쿼리(develop부터 있던 것)는 다른 PR에 영향이 없어요.

### 결함은 아니지만 중간 단계에서 생기는 문제

| 여기까지만 머지 | 일어나는 일 |
|---|---|
| #16 | dev DB에 V2 이전. 화면·API는 지금처럼 로그인 없이 동작해요. 위 두 결함만 있어요 |
| #16 + #17 | API는 로그인을 요구하는데 **로그인 화면은 #18에서 생겨요.** 기존 관계도는 V2에서 모두 운영자 소유 `PRIVATE`가 되므로 **dev 화면에서 관계도를 열면 404, 고치면 401**이에요. dev를 쓸 수 없어요 |
| #16 ~ #18 | 초대로 3명이 같은 관계도를 고칠 수 있는데, 저장은 아직 예전 방식(카드·관계 글 통째 저장)이에요. **동시에 고치면 서로의 변경을 덮어써요.** 한 줄 단위 연산과 충돌 409는 #19에서 생겨요 |
| #16 ~ #19 | 계획한 상태 |

### develop 머지와 dev 자동 배포

- `.github/workflows/deploy.yml`은 develop에 push되고 `backend/**`, `frontend/**`, `deploy/**`, 워크플로 파일이 바뀌면 돌아요. → **#15(문서만)는 배포하지 않고, #16~#19는 머지할 때마다 dev에 배포해요.**
- 배포는 `deploy.sh dev`: 새 백엔드로 바꾸기 **직전에** `pg_dump`로 서버 디스크 `backups/`에 한 벌 남기고(최근 5개만), 새 백엔드가 켜지면서 Flyway가 바로 이전해요 (#16 V2, #17 V3, #18 V4, #19 V5).
- 같은 브랜치 배포는 `concurrency`로 하나씩 돌고, 기다리는 것이 여럿이면 GitHub가 가장 최근 것만 남겨요. 빨리 이어서 머지하면 중간 배포가 건너뛰어질 수 있어요(그래도 Flyway는 남은 이전을 한 번에 돌려요).
- 되돌리기는 **DB 복원뿐이에요.** Flyway 이전은 앞으로만 가요. #16 전 이미지(develop, `ddl-auto=update`)를 이전된 DB에 다시 켜면 옛 `work_id` 칸을 빈 채로 다시 만들어서 시점·소속이 작품과 끊긴 것처럼 보여요. 이미지만 되돌리지 말고 덤프로 복원해야 해요.
- 세션이 메모리에 있어서 배포할 때마다 dev 사용자는 다시 로그인해야 해요.

### 머지 전에 할 일

1. dev DB를 **서버 밖에** 한 벌 남기기: 서버에서 `./backup.sh`(S3로 올림)를 한 번 돌리거나, 매일 백업(cron)이 최근에 성공했는지 S3에서 확인. 서버 디스크의 `backups/`는 5개만 남아서 배포가 여러 번 이어지면 Flyway 전 덤프가 밀려날 수 있어요.
2. dev가 develop 최신(`ddl-auto=update`)으로 한 번은 켜져 있었는지 확인 (#16 V1 baseline 조건).
3. dev Parameter Store에 3단계 이후 값이 있는지: `ADMIN_USERNAME/PASSWORD/EMAIL`, `MAIL_PROVIDER`(SES 준비 전에는 `log`), `APP_BASE_URL`(사이트 주소와 정확히 같아야 WebSocket Origin 확인이 통과).

### 권하는 순서

**권고: 모두 쌓은 뒤 develop에 한 번에.** 위에서부터 아래로 합쳐요.

1. #19를 `signup/4-share`에, #18을 `signup/3-account`에, #17을 `signup/2-flyway`에, #16을 `signup/1-policy`에 머지 (이 머지들은 develop push가 아니어서 배포가 돌지 않아요. CI는 PR마다 돌아요)
2. 위 "머지 전에 할 일" 1~3
3. #15(이제 1~5단계가 모두 들어 있음)를 develop에 머지 → dev 배포 한 번, Flyway V2~V5 한 번, 덤프 한 번
4. dev에서 확인: 로그인, 예전 주소 `/maps/{id}?s=`, 관계도 열기, 두 계정 실시간 편집

다른 길:
- 하나씩 develop에 머지하려면 앞 단계 결함 수정 2개를 #16·#17로 옮기고, #17과 #18 사이(dev를 쓸 수 없는 상태)와 #18과 #19 사이(덮어쓰기)는 짧게 지나가야 해요. 그동안 `gh workflow disable 배포`로 배포를 멈췄다가 마지막에 `workflow_dispatch`로 한 번 돌리는 방법도 있어요. 단계가 늘어나서 권하지 않아요.

---

## 4. 요구사항 대비 검증 증거표

"자동"은 `./gradlew test`(CI에서도 돌아요), "Postman"은 `docs/api/stage*.postman_collection.json` 실행 기록(각 PR 본문), "수동"은 PR 본문의 브라우저 확인 기록이에요. 이번에 더한 것은 **굵게** 적었어요.

### DB 이전과 복구, 기존 주소

| 항목 | 증거 |
|---|---|
| 예전 표(V1) + 예전 데이터 → 최신(V5), Postgres 16 | 자동 `MigrationTest.postgresLegacyDataMovesToMaps` (Testcontainers) |
| 같은 내용, H2 | 자동 `H2MigrationTest.h2LegacyDataMovesToMaps` |
| map.id = work.id (예전 `/maps/{id}` 번호 유지), 새 번호 MAX+1 | 자동 `MigrationTest.check` |
| 실제 develop jar가 만든 DB를 덤프·복원해서 이전, 이전한 DB를 다시 덤프·복원해서 기동 | 수동 #16 본문 "복제본 이전과 복구" (V2까지) |
| **V5까지 이전한 DB를 `pg_dump -Fc` → 새 DB에 `pg_restore` → 백엔드 `validate` 기동** | **수동 2026-12-09 (이 문서): `Successfully validated 5 migrations`, `Schema "public" is up to date`, `/api/maps/2/brief` 200, 사진 200 (30000바이트)** |
| 예전 주소 `/maps/{id}?s={시점}` 화면 | 수동 #16 (`/maps/2?s=3` 브라우저 확인). 화면 자동 시험은 없음 |
| 운영 데이터로 이전 | 없음 (운영 DB는 비어 있어서 V1부터 돌아요) |

### 역할별 권한 (작성자·공동작업자·비멤버 회원·비회원·운영자)

| 대상 | 증거 |
|---|---|
| API 읽기·쓰기 × 비공개·공개 | 자동 `AccessTest.privateMap`, `AccessTest.publicMap` (역할 5개 모두, `@EnumSource`), `sharedWorkInfo`, `creatingMapNeedsLogin` |
| 초대·멤버·공개 범위·지우기 (작성자만) | 자동 `ShareTest.inviteAcceptAndEdit`, `inviteRules`, `capacityIsThreeAndRemovalCutsAccess`, `ownerDeletesMap`. Postman stage4 |
| 사진 | 자동 `AccessTest.privateMap`·`publicMap`(역할 5개, 사진 읽기·올리기), `privatePhotoRevalidatesWithEtag` |
| 소켓: 비회원 401, 비멤버 회원 404(비공개)·403(공개), 다른 Origin 403, 작성자·공동작업자 101 | 자동 `SocketTest.onlyMembersWithRightOriginCanConnect` |
| **소켓: 운영자(멤버 아님) 404(비공개)·403(공개)** | **자동 `SocketTest.adminWhoIsNotMemberCannotConnect` (새로 더함)** |
| 연산이 다른 관계도의 줄을 못 건드림 | 자동 `OpTest.cannotTouchOtherMapsRecords` |

### 공개 철회 (캐시 포함)

| 항목 | 증거 |
|---|---|
| 비공개로 돌리면 작품 페이지·brief·사진에서 바로 빠짐 | 자동 `ShareTest.publicMapOnWorkPageShowsOnlySnapshotNames` |
| **공개 사진 `max-age=60, public` → 비공개로 돌리면 비회원·비멤버·운영자는 (예전 ETag를 들고 와도) 사진·시점 404, 멤버는 `no-cache, private`. 신고로 내림도 같음** | **자동 `AccessTest.withdrawingPublicStopsPhotoAndCache` (새로 더함)** |
| 비공개 사진 ETag/304, 비공개로 바뀐 뒤 같은 ETag로 비회원 404 | 자동 `AccessTest.privatePhotoRevalidatesWithEtag` |
| 신고로 내림 = 비공개처럼, 작성자 재공개 409 | 자동 `ShareTest.adminHideAndUnhide` |
| 비공개로 돌려도 멤버 소켓은 유지 | 자동 `SocketTest.goingPrivateKeepsMembers` |
| 공개를 거둔 뒤 브라우저·중간 캐시에 남은 사진 (최대 60초) | 정책으로 받아들인 한계 (정책 5장 "사진과 캐시"). 시험 없음 |

### 스포일러 확인 창

| 항목 | 증거 |
|---|---|
| brief는 작품 이름·시점 이름·회차만 (비회원도) | 자동 `ShareTest.publicMapOnWorkPageShowsOnlySnapshotNames` (`affiliations` 없음 확인) |
| 확인 전에는 내용·사진 API를 부르지 않음, 시점을 바꾸면 다시 물음, 회차 없으면 경고 | 수동 #18 (브라우저 `performance.getEntriesByType('resource')`로 부른 API 확인) |
| 화면 자동 시험 | **없음** (프론트에 시험 도구가 없어요) |

### 드래그

| 항목 | 증거 |
|---|---|
| 끄는 위치는 저장 안 함, 초당 20개까지, 보낸 사람에게 안 돌아옴, 이상한 값 버림 | 자동 `SocketTest.dragIsRelayedNotStoredAndLimited` |
| 놓을 때 `position.set` 하나 저장, 위치는 마지막이 이김 | 자동 `OpTest.lastPositionWinsWithoutRev` |
| 남이 끄는 카드 점선·이름표, 저장 안 됨 | 수동 #19 (두 계정 브라우저) |
| 부하 (3명이 한 관계도, 1초 10번) | k6 `docs/load/live.js` (README, 이 문서 1절) |

### 재접속과 멱등성

| 항목 | 증거 |
|---|---|
| 같은 `clientOpId`는 한 번만 | 자동 `OpTest.sameClientOpIdAppliesOnce` |
| 다시 붙으면 놓친 연산을 순서대로 | 자동 `SocketTest.reconnectGetsMissedOpsInOrder`, `OpTest.missedOpsComeBackInOrder` |
| 기록이 빠졌으면 다시 읽기(`reload`) | 자동 `OpTest.missedOpsComeBackInOrder` |
| **500개 넘게 놓쳤으면 다시 읽기, 딱 500개는 그대로** | **자동 `OpTest.tooManyMissedOpsAskForReload` (새로 더함)** |
| 동시 연산 seq 겹침 없음, 줄마다 한 명만 이김 | 자동 `OpRaceTest.parallelOpsGetDistinctSeqAndOneWinnerPerLine`, `OpRacePostgresTest` |
| 같은 줄 충돌 409 (둘 다 보여 줌) | 자동 `OpTest.sameLineEditedTwiceGivesConflictWithBothVersions` |
| 화면: 끊김 표시, 다시 붙으며 놓친 줄 받기 | 수동 #19 |

### 세션 취소

| 항목 | API·세션 | 소켓 |
|---|---|---|
| 로그아웃 | 자동 `AuthTest.logoutEndsSession` | 자동 `SocketTest.logoutCutsThatSessionOnly` |
| 비밀번호 재설정 (모든 세션) | 자동 `AuthTest.resetEndsAllSessionsAndTokenWorksOnce` | 자동 `SocketTest.passwordResetCutsAllSessions` |
| 탈퇴 | 자동 `WithdrawTest.withdrawDeletesOwnedMapsAndLeavesOthers` | 자동 `SocketTest.withdrawCutsTheUserAndTheirMaps` |
| **세션 만료 (서버가 지움)** | 설정 `server.servlet.session.timeout=7d` | **자동 `SocketTest.expiredSessionIsCutOff` (새로 더함: Tomcat 세션을 직접 만료시켜 4401, 다시 붙기 401, 같은 계정의 다른 세션은 유지)** |
| 멤버 제외·나가기·관계도 지우기 | 자동 `ShareTest.capacityIsThreeAndRemovalCutsAccess` | 자동 `SocketTest.removedMemberIsCutOff`, `leavingCutsOff`, `deletingMapCutsEveryone` |

---

## 5. PNG 내보내기와 공개 사진 정책

### 충돌

- 12-09 결정으로 정책 2장이 바뀌어 **공개 관계도의 사진은 비회원도 화면에서 봐요.**
- 그 전 정책은 이미지로 저장할 때 사진을 넣지 않는 쪽이었어요. "화면에서는 보이는데 파일에는 없다"가 맞는지가 충돌이었어요.

### 해소 (정책 5장 "이미지로 저장", #18에서 구현)

| 무엇 | 바뀐 것 | 그대로인 것 |
|---|---|---|
| 정책 | 저장 창에 "사진 넣기" 체크. 멤버에게만 보이고 기본 꺼짐, 켜면 권리 안내. 비멤버는 사진 없이 이름 첫 글자 | 공개 사진은 화면에서 누구나 봄 (2장). 비공개는 멤버만 |
| 서버 | 바뀐 것 없음 | 사진 API 권한은 "관계도를 볼 수 있으면 사진도"(`AccessGuard.readSnapshot`). 공개 `public, max-age=60`, 비공개 `private, no-cache` |
| 화면 | `ExportDialog`(`member={canEdit}`), `exportImage`(`photos` 끄면 `photoUrl: null`, `letter: true`) | 카드의 사진 표시 |

### 화면별 동작

| 누가 | 관계도 | 화면에서 사진 | 이미지로 저장 |
|---|---|---|---|
| 작성자 | 모두 | 보임 | "사진 넣기" 체크 보임, 기본 꺼짐, 켜면 권리 안내 후 사진이 든 PNG |
| 공동작업자 | 모두 | 보임 | 작성자와 같음 (막지 않음) |
| 비멤버 회원·비회원 | 전체 공개 | 보임 | 체크 없음. 사진 자리에 이름 첫 글자. 사진을 다시 내려받지 않음 |
| 비멤버 회원·비회원 | 비공개·신고로 내림 | 관계도 자체가 404 | 해당 없음 |

- 한계: 비멤버도 화면에 보이는 공개 사진은 브라우저에서 따로 저장할 수 있어요. PNG 제한은 권리 위험을 줄이는 장치이고, 기술로 막는 것은 아니에요 (정책 5장의 이유와 같아요).
- 시험: 서버 사진 권한은 자동 시험(4절). 저장 창의 체크 표시·첫 글자는 수동 #18만 있고 화면 자동 시험은 없어요.

---

## 남은 위험

1. **호스트 메모리는 조건부예요.** OS 몫·스왑·ARM을 재지 못했어요. 컨테이너 상한 합계(1920MiB)가 OS 몫과 합쳐 2GiB를 넘어서, 둘 다 바쁠 때 스왑을 쓸 수 있어요.
2. **시점 보기가 모든 카드 사진을 읽어요.** 사진 상한 2MB와 카드 수 무제한이 겹치면, 공개 관계도 하나로 메모리를 크게 쓰게 만들 수 있어요.
3. 사진 올리기 요청 본문에 상한이 없어요 (로그인한 멤버만 할 수 있어요).
4. 중간 단계만 develop에 머지하면 dev를 쓸 수 없거나(#17) 덮어쓰기가 생겨요(#18). 되돌리기는 DB 복원뿐이에요.
5. 스포일러 확인 창과 화면 드래그, PNG 저장 창은 자동 시험이 없어요 (수동 기록만).
6. 이전 단계에서 넘어온 것: SES 도메인 인증, 약관·개인정보처리방침 법률 검토, 권리자 신고 연락처.

## 결정할 것

1. **통합 방법**: 모두 쌓은 뒤 develop에 한 번 (권고) / 하나씩 (앞 단계 수정 옮기기 + 배포 멈추기 필요)
2. **머지 전 dev 백업**: `backup.sh`를 한 번 돌릴지, 최근 S3 백업 확인으로 갈음할지
3. **서버 크기**: 배포 뒤 `free -m`·`docker stats`로 조건을 확인하고 t4g.small 유지 / 미리 t4g.medium(월 +$15.18) / dev를 다른 곳으로
4. **사진 상한**: 2MB 그대로 / 화면이 만드는 크기에 맞춰 낮추기(예: 300KB, 한 줄 수정) — 공개 전에 정하기를 권해요
5. **시점 보기의 사진 읽기**: 공개 전에 `card_photo` 표로 떼기(Flyway V6) / 공개 뒤 다음 단계로
6. **요청 본문 상한** (Caddy `request_body`): 다음 배포 설정 변경에 넣을지
