# 등장인물 관계도 메이커

웹소설 인물과 관계를 한 줄씩 적으면 관계도를 그려 주는 프로그램이에요.

- `backend/` : Spring Boot 4 (Java 17+, Gradle). 내 컴퓨터에선 H2 파일 DB, dev·운영 서버에선 PostgreSQL
- `frontend/` : React 19 + Vite + TypeScript, 관계도는 [React Flow](https://reactflow.dev), 자동 배치는 d3-force

## 문서

- [디자인 규칙](docs/DESIGN.md): 다크 모드, 글꼴 변수, 관계 색 직접 고르기, 인물 카드, 관계선
- [운영 정책](docs/POLICY.md): 크롤링 안 함, 직접 입력, 본문 저장 안 함, 공개 범위(비공개·전체 공개), 3명 실시간 공동 편집, 작품 페이지, 스포일러 확인 창, 계정·탈퇴·비밀번호 찾기, 권리자 신고, 개발 순서
- [이용약관](docs/legal/terms.md), [개인정보처리방침](docs/legal/privacy.md): **초안, 법률 검토 필요**

## 실행 방법

필요한 것: **Java 17 이상**, **Node.js 20 이상**

1. 서버 켜기 (터미널 1)
   ```
   cd backend
   gradlew.bat bootRun        # Windows
   ./gradlew bootRun          # macOS / Linux
   ```
   IntelliJ에서는 `backend` 폴더를 열고 `CharacterMapApplication`을 실행해도 돼요.
   처음 켜면 예시 작품 하나가 들어가요. DB 파일은 `backend/data/`에 생겨요.

2. 화면 켜기 (터미널 2)
   ```
   cd frontend
   npm install
   npm run dev
   ```
3. 브라우저에서 http://localhost:5173 을 열면 홈 화면이 나와요. 작품을 고르면 그 작품의 관계도(`/maps/{id}`)로 가요.

## DB와 환경

| 환경 | 켜는 법 | DB |
|---|---|---|
| 내 컴퓨터 (기본) | `./gradlew bootRun` | H2 파일 (`backend/data/`), 설치할 것 없음 |
| dev 서버 (develop 브랜치) | `SPRING_PROFILES_ACTIVE=dev` | PostgreSQL |
| 운영 서버 (main 브랜치) | `SPRING_PROFILES_ACTIVE=prod` | PostgreSQL |

dev·운영은 접속 정보를 환경 변수 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`로 받아요. 비밀번호는 저장소에 적지 않아요.

내 컴퓨터에서도 Postgres로 켜 보고 싶으면 Docker로 띄울 수 있어요.
```
docker compose up -d
cd backend
SPRING_PROFILES_ACTIVE=dev DB_URL=jdbc:postgresql://localhost:5432/charactermap \
  DB_USERNAME=charactermap DB_PASSWORD=charactermap ./gradlew bootRun
```
표는 처음 켤 때 Flyway가 만들어요. 사진은 Postgres에선 `bytea` 칸에 들어가요.

### 표 바꾸기 (Flyway)

- 표는 **Flyway 이전 파일**로만 만들고 바꿔요. Hibernate는 `ddl-auto=validate`로 엔티티와 표가 맞는지 확인만 해요 (모든 프로필).
- 파일은 DB 종류별로 따로 둬요: `backend/src/main/resources/db/migration/postgresql/`, `.../h2/`. 새 파일은 두 곳에 같은 번호로 함께 만들어요.
  - `V1__base.sql`: Flyway 전 `ddl-auto=update`가 만들던 표 그대로 (develop `4d78708` 기준)
  - `V2__map.sql`: 작품과 관계도 분리(`map`), 시점·소속을 관계도로 옮기기, 시점 회차(`episode`), 운영자 계정
- Flyway 전에 만든 DB(dev 서버, 내 컴퓨터 `backend/data/`)는 처음 켤 때 **V1로 baseline**을 잡고 V2부터 돌려요 (`baseline-on-migrate`, `baseline-version=1`). 빈 DB는 V1부터 돌려요.
- 이전 시험: `./gradlew test --tests '*Migration*'` (H2는 늘, Postgres는 Docker가 있으면 Testcontainers로).
  - `V3__account.sql`: 계정 칸(비밀번호 해시·이메일·인증·약관 동의), 메일 토큰(`account_token`), 관계도 멤버(`map_member`)
  - `V4__share.sql`: 초대(`invite`), 멤버 자리 번호(`seat` 1~2, `(map_id, seat)` 유일: 작성자 포함 3명), 신고로 내림(`map.hidden_at`, 지금은 쓰지 않음), 운영자 처리 기록(`admin_log`)
  - `V6__admin_removal.sql`: 운영자 강제 삭제 기록(`admin_removal`). 외래 키 없이 남고, DB 트리거가 고치기·지우기를 막아요
  - `V7__removal_scope.sql`: 강제 삭제 기록에 실제로 지운 범위(`scope`, 수와 번호만)
  - `V8__work_owner.sql`: 작품마다 주인(`work.owner_id`). 여러 회원 관계도가 같이 가리키던 예전 작품은 관계도 작성자마다 나눠요
  - `V9__work_per_map.sql`: 작품 하나에 관계도 하나. 같은 작성자의 관계도 여럿이 같이 가리키던 작품도 관계도마다 나눠요

### 계정과 로그인

- 로그인은 세션 쿠키(`JSESSIONID`, HttpOnly·Secure·SameSite=Lax, 7일)예요. 세션은 서버 메모리에 있어서 서버를 다시 켜면 다시 로그인해요.
- GET이 아닌 요청은 `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 머리글로 보내야 해요. `frontend/src/api.ts`가 알아서 붙여요.
- 내 컴퓨터에서 `http://`로 켜면 Secure 쿠키가 저장되지 않으니 `COOKIE_SECURE=false`로 켜요. Vite(5173)로 열면 같은 출처라 괜찮아요.
- 운영자 계정은 환경 변수로 만들어요: `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `ADMIN_EMAIL` (값은 저장소에 적지 않아요. 서버는 SSM에서).
- 메일은 `MAIL_PROVIDER=log`(기본)면 보내지 않고 로그와 `MAIL_DIR`(기본 `backend/data/mail/`) 파일에 남겨요. 인증·재설정 링크는 거기서 열어요. `ses`는 AWS SES로 보내요 ([deploy/README.md](deploy/README.md)).

```
cd backend
COOKIE_SECURE=false ADMIN_USERNAME=admin ADMIN_PASSWORD=<내 비밀번호> ADMIN_EMAIL=<내 메일> ./gradlew bootRun
```

## 화면

- **홈** (`/`): 작품 검색(누르면 작품 페이지, 같은 이름이 없을 때만 새로 만들기), 받은 초대(수락·거절), 내 관계도(최근에 고친 순, 인물·관계·작품 수), 참여 중(작성자 아이디), 작품 둘러보기(장르별). 비회원에게는 내 관계도 대신 "로그인하고 내 관계도 만들기". 자세한 구성은 [디자인 규칙 14장](docs/DESIGN.md).
- **작품 페이지** (`/works/{작품 id}`): 전체 공개 관계도를 회차 순으로(회차 없으면 "회차 미표시"). 관계도마다 시점 이름·회차만 보여 줘요. 운영자는 여기서 작품 이름·장르를 고쳐요.
- **관계도** (`/maps/{관계도 id}`, `?s={시점 id}`로 시점 고르기. 예전 작품 id 주소는 같은 번호의 관계도로 그대로 열려요): 멤버에게는 아래 "쓰는 법"의 편집 화면, 공개 관계도를 보는 비멤버에게는 읽기 전용 화면이에요. 비멤버는 시점마다 "○화까지 내용이 있어요" 확인을 누른 뒤에야 내용과 사진을 불러와요(정책 8장). 머리줄 "공유"에서 공개 범위·초대·멤버·지우기, "이미지로 저장"에서 사진 넣기(멤버만)를 골라요.
- **계정** (`/login`, `/signup`, `/verify`, `/forgot`, `/reset`, `/account`, `/invites/{id}`): [디자인 규칙 16장](docs/DESIGN.md). 로그인이 필요한 곳은 `/login?next=`로 보냈다가 돌아와요.
- **이용약관** (`/terms`), **개인정보처리방침** (`/privacy`): `docs/legal/`의 초안을 그대로 보여 줘요.

## 쓰는 법

- 오른쪽 **관계 목록** 위 칸에 인물 A, 방향(→ ↔ –), 인물 B, 관계를 적고 "추가". 인물 A만 적으면 관계 없는 인물로 들어가요.
- 각 줄의 **별**을 누르면 주요 관계가 되어 고른 색으로 그려져요. 별표가 없는 관계는 진회색, 끝난 관계는 연회색이에요.
- 줄 앞 **색 점**을 누르면 색 견본 8개와 "직접 고르기"가 나와요. 색은 시점마다 따로 저장돼요.
- **수정**에서 이름·방향·관계와 상태(모두 앎 / 비밀 / 끝남)를 바꿔요. 비밀은 점선, 끝남은 연회색 선이에요.
- **글로 한꺼번에 입력**: 여러 줄을 붙여넣어 목록을 통째로 바꿔요.

  | 적는 법 | 뜻 |
  |---|---|
  | `카엘 → 이서하 : 짝사랑` | 카엘이 이서하를 짝사랑 (화살표 한쪽) |
  | `이서하 ↔ 이도윤 : 남매` | 서로 같은 관계 (화살표 양쪽) |
  | `A - B : 소꿉친구` | 방향 없음 |
  | `A → B : 비밀 연인 [비밀]` | 숨긴 관계 (점선) |
  | `A → B : 스승 [끝남]` | 끝난 관계 (연회색) |
  | `레아` | 관계 없는 인물만 추가 |

- 인물 카드를 누르면 오른쪽에 사진 올리기, 주요 인물 표시/해제, 소속, 뱃지, 설명이 나와요.
- **소속**을 누르면 그 소속 인물과 그들끼리의 관계만 진하게 보여요.
- 머리줄의 "○○ 기준"을 누르면 시점을 바꾸거나, 지금 시점을 복사해서 새 시점을 만들어요.
- "이미지로 저장"은 지금 시점의 관계도를 늘 밝은 모드 PNG로 저장해요.

예전 버전에서 쓰던 관계 글(`relationsText`)은 화면을 처음 열 때 한 줄씩 저장으로 자동으로 옮겨요. 예전 색 표시(`[적]` 등)는 지워져요.

## 구조

```
backend/src/main/java/com/example/charactermap
├── domain/       엔티티: Work(공용 작품 정보) ← RelMap(관계도, 표 이름 map: 작성자·공개 범위·소속 목록) → Snapshot(시점, 회차)
│                 → RelationLine(관계 한 줄: 색·별표·상태), CharacterCard(인물 카드), Affiliation(소속)
│                 Account(계정), AccountToken(인증·재설정 토큰, 해시만), MapMember(관계도 멤버, 자리 1~2),
│                 Invite(초대, 7일), AdminLog(운영자 처리 기록)
├── repository/   WorkRepository, MapRepository, SnapshotRepository, AffiliationRepository, AccountRepository,
│                 TokenRepository, MemberRepository, InviteRepository, AdminLogRepository (getOrThrow: 없으면 404)
├── service/      WorkService(작품·찾기·장르), MapService(관계도), HomeService(홈 내 관계도·숫자), SnapshotService(시점 읽기),
│                 OpService(한 줄 단위 연산: 순서·충돌·중복 막기·기록), CardService(사진·공개 여부),
│                 AccountService(가입·인증·로그인·재설정·탈퇴), AccessGuard(관계도마다 읽기·편집 권한),
│                 ShareService(초대·수락·멤버·공개 범위·지우기), AdminService(운영자 강제 삭제·기록)
├── share/        AccessChanged (볼 수 있는 사람이 바뀜 → 실시간 연결 끊기)
├── live/         Hub(관계도별 연결 목록·알림·끊기), LiveSocket(/ws/maps/{id}), Handshake(세션·권한 확인), Peer, LiveConfig
├── security/     SecurityConfig(세션·CSRF·주소별 규칙), SessionCheck(비밀번호를 바꾸면 옛 세션 끊기), RateLimiter(횟수 제한),
│                 Tokens(토큰 만들기·해시), CurrentUser, AdminSetup(환경 변수로 운영자 계정을 처음 한 번만), AdminRotation(--rotate-admin-password로만 비밀번호 바꾸기)
├── mail/         Mailer: LogMailer(로그·파일, 기본), SesMailer(AWS SES), Outbox(실패해도 요청은 남기고 링크 붙이기)
├── web/          HomeController, WorkController, MapController, SnapshotController, CardController, OpController,
│   │             AuthController, AccountController, InviteController, AdminController, ApiExceptionHandler (오류를 {detail, code} 응답으로)
│   └── dto/      응답 모양(MapDetail, SnapshotDetail, CardDto, RelationDto …)과 요청 모양(Requests, AccountDtos)
├── common/       NotFoundException, BadRequestException, ApiError(상태·코드)
└── config/       SampleData (DB가 비었을 때 예시 작품)

frontend/src
├── main.tsx          주소에 따라 홈 / 관계도 화면 고르기
├── router.tsx        작은 주소 이동 (/, /maps/{id}, /works/{id}, 계정 화면), Link
├── account/          로그인 상태(session), 계정 버튼, 로그인·가입·인증·찾기·재설정·내 계정·초대 화면
├── work/             작품 페이지
├── share/            공유 창, 공개 열람 확인 창, 이미지 저장 창, 읽기 전용 옆 칸
├── App.tsx           관계도 편집 화면
├── live/             실시간: useLive(연결·다시 연결·놓친 연산 받기), ops(연산 모양), ConflictDialog(충돌 창)
├── home/             홈 화면: Home, SiteHeader, WorkSearch, HeroMap, TypedLine, Ribbon, MyMaps,
│                     PopularMaps·FreshSnapshots(숨김), BrowseWorks, home.css
├── features.ts       아직 숨겨 둔 홈 섹션 켜고 끄기
├── genres.ts         장르 추천 목록, "기타"
├── palette.ts        관계 색 견본 8개(색 이름으로 저장), 주요 관계만 색 규칙, 대비 검사
├── theme.ts          다크 모드 (기기 설정 → 사용자가 고른 값 기억)
├── geometry.ts       관계선 모양: 휘기, 카드 돌아가기, 3개 이상 합치기, 이름표 비키기
├── look.ts           선 색·굵기·흐림 (선 강조 > 소속 강조 > 인물 선택)
├── parse.ts          "글로 한꺼번에 입력" 해석
├── layout.ts         새 인물 자동 배치 (d3-force)
├── exportImage.tsx   이미지로 저장 (밝은 모드 PNG)
├── api.ts            서버 호출
└── components/       RelationMap, PersonCard/PersonNode, LineEdge, RelationList, PersonPanel, AffiliationSection, Header
```

## API

계약은 [docs/api/openapi.yaml](docs/api/openapi.yaml)이에요. 권한(정책 5장): 비공개 관계도는 멤버만 보고(아니면 404), 전체 공개는 누구나 읽어요. 바꾸는 요청은 멤버만 (비회원 401, 비멤버 403).
Postman으로 확인: `postman collection run docs/api/stage3.postman_collection.json --env-var admin=<아이디> --env-var adminPass=<비밀번호>`,
4단계는 `stage4.postman_collection.json`에 인증을 마친 회원 둘도 넘겨요 (`userA passA userB passB emailB`).
5단계(실시간)는 `stage5.postman_collection.json`에 셋째 회원(`userC passC`)도 넘겨요. 실시간 설계는 [docs/realtime.md](docs/realtime.md), 부하 측정은 [docs/load/README.md](docs/load/README.md)에 있어요.

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | /api/auth/me | 로그인한 사람(없으면 null)과 약관 버전 |
| POST | /api/auth/signup · verify · resend | 가입 `{username, password, email, ageConfirmed, termsAgreed, termsVersion}` / 이메일 인증 `{token}` / 인증 메일 다시 |
| POST | /api/auth/login · logout | 로그인 `{username, password}` / 로그아웃 |
| POST | /api/auth/forgot · reset | 비밀번호 재설정 메일 `{email}` / 새 비밀번호 `{token, password}` (모든 세션 끊김) |
| GET / DELETE | /api/account | 내 계정·탈퇴 안내 / 탈퇴 `{password}` |
| GET | /api/works/{id}/maps | 작품 페이지: 전체 공개 관계도(시점 이름·회차만) |
| GET | /api/maps/{id}/brief | 확인 창용: 작품 이름, 시점 이름·회차 |
| PATCH / DELETE | /api/maps/{id} | 공개 범위 `{visibility}` / 관계도 지우기 (작성자만) |
| GET | /api/maps/{id}/members | 작성자·공동작업자·(작성자에게만) 대기 중인 초대 |
| DELETE | /api/maps/{id}/members/{accountId} | 작성자가 제외 / 본인이 나가기 |
| POST | /api/maps/{id}/invites | 초대 `{email}` (작성자만, 인증된 회원만) |
| GET | /api/invites · /api/invites/{id} | 받은 초대 |
| POST | /api/invites/{id}/accept · decline | 수락(정원이 찼으면 409 FULL) / 거절 |
| DELETE | /api/invites/{id} | 초대 취소 (작성자만) |
| POST | /api/auth/admin/login | 운영자 전용 로그인 (회원 로그인으로는 운영자가 못 들어와요) |
| DELETE | /api/admin/maps/{id} · /api/admin/cards/{id}/photo · /api/admin/works/{id} | 운영자 강제 삭제 `{category, reason}` (PHOTO·NAME·COPYRIGHT, 이유 필수) |
| GET | /api/admin/removals?mapId= | 강제 삭제 기록 (운영자만, 고치는 API는 없어요) |
| GET | /api/home | 홈 내 관계도 목록(최근에 고친 순)과 숫자(인물·관계·작품) |
| GET / POST | /api/works | 작품 목록(`?q=`로 제목 찾기, 장르·전체 공개 관계도 수) / 만들기 `{title, genre?}` |
| GET | /api/works/{id} | 공용 작품 정보 (같은 제목 작품도 따로따로) |
| POST | /api/maps | 새 관계도 `{workId}` (빈 시점 "처음"과 함께) |
| GET | /api/maps/{id} | 관계도(작품 정보, 작성자, 공개 범위, 시점·소속 목록) |
| GET | /api/snapshots/{id} | 시점의 관계·인물 카드 (줄마다 `rev`) |
| POST | /api/maps/{id}/ops | 한 줄 단위 연산 `{type, clientOpId, …}` (관계·카드·위치·소속·시점). 남이 먼저 고쳤으면 409 `{by, mine, theirs}` |
| GET | /api/maps/{id}/ops?after={seq} | 놓친 연산 (500개가 넘거나 지워졌으면 `reload`) |
| GET / PUT / DELETE | /api/snapshots/{id}/photo?name= | 카드 사진 (올리기·지우기도 연산으로 알림) |
| WebSocket | /ws/maps/{id} | 실시간 연결 (멤버만, Origin·세션 확인). 연산 알림·끄는 중 위치·함께 편집 중인 사람 |

## 진행 단계

1. 입력하면 자동으로 그려지는 관계도 ✅
2. 인물 카드·뱃지 직접 수정 ✅
3. 작품별 시점 관계도 (시즌 1 기준, 100화 기준 …) ✅ (시점 만들기·바꾸기, 이미지로 저장)
4. 실제 작품으로 써보고 다듬기

다음 순서 (2026-12-09 바꿈, 자세한 건 [운영 정책 12장](docs/POLICY.md)). 공동 편집을 실시간으로 하고 공개 사진을 비회원에게도 보여 주기로 해서, 계정과 권한을 먼저 만들어요.

5. 홈 화면·내 관계도 목록 ✅
6. 정책 문서와 약관·개인정보처리방침 초안
7. 표 이전 도구(Flyway), 작품·관계도 분리, 시점 회차
8. 계정: 가입, 이메일 인증, 로그인, 비밀번호 재설정, 탈퇴, API 권한 검사 (서버. 화면은 9단계)
9. 공유·공개·화면: 초대(3명), 공개 범위, 작품 페이지, 공개 열람 확인 창, 계정 화면, 운영자 강제 삭제(2026-12-10 신고로 내림 대신)
10. 3명 실시간 편집 (WebSocket) ✅ ([설계](docs/realtime.md), [부하 측정](docs/load/README.md))
11. 그다음: 변경 기록·되돌리기, 복사해 가기, 좋아요, 수정 제안, 알림 센터, 신고 화면
