# 실시간 공동 편집 (5단계)

관계도 하나를 작성자와 공동작업자 2명, 최대 3명이 같이 고쳐요. 정책은 [POLICY.md](POLICY.md) 5장, 화면은 [DESIGN.md](DESIGN.md) 9장이에요.

## 한눈에

```
화면 ── POST /api/maps/{id}/ops ──▶ OpService ──(커밋 뒤)──▶ Hub ──▶ 같은 관계도의 모든 연결
  ▲                                     │ 관계도 줄 잠금, version+1, map_op 기록
  └──── WebSocket /ws/maps/{id} ◀───────┘ {"t":"op", seq, …}
```

- **저장은 HTTP로만** 해요. WebSocket은 알림, 끄는 중 위치, 함께 편집 중인 사람만 날라요. 그래서 연결이 끊겨도 저장 규칙(권한·CSRF·검사)은 그대로예요.
- 서버가 순서를 정해요: 연산마다 관계도 줄을 `SELECT … FOR UPDATE`로 잠그고 `version`을 1 올려 그 값을 `seq`로 씁니다. 같은 관계도의 연산은 하나씩 차례로 들어가요.
- 알림은 **커밋이 끝난 뒤**에만 보내요. 롤백된 연산은 아무에게도 가지 않아요.

## 연산

`POST /api/maps/{id}/ops` 본문 `{type, clientOpId, …}`. 응답은 저장된 줄(`rev` 포함)과 `seq`.

| 종류 | 대상 |
|---|---|
| `relation.add / update / delete` | 관계 한 줄 |
| `card.add / update / delete` | 인물 카드 (지우면 그 인물의 관계도 지움) |
| `position.set / clear` | 카드 위치 하나 / 시점 전체 자동 배치 |
| `affiliation.add / update / delete` | 소속 (모든 시점에 반영) |
| `snapshot.add / update` | 시점 만들기(복사) / 이름·회차 |
| `photo.set / photo.delete` | 사진 올리기·지우기 (`PUT/DELETE /api/snapshots/{id}/photo`가 연산으로 기록). 운영자 강제 삭제(`DELETE /api/admin/cards/{id}/photo`)도 `photo.delete`로 남아 열린 화면에 바로 반영돼요 (`by`는 운영자 아이디) |

- **고정 ID**: 줄마다 서버가 준 id로 가리켜요. 글 전체를 통째로 저장하지 않아요.
- **줄마다 rev**: `update`·`delete`는 내가 본 `rev`를 보내요. 그사이 남이 고쳤으면 `409 CONFLICT` `{detail: "○○님이 방금 이 줄을 고쳤어요.", by, mine, theirs}`. 화면은 남의 것을 먼저 보여 주고 "내 것으로 바꾸기"를 고르면 새 rev로 다시 보내요.
- **위치는 마지막이 이겨요**: `position.set`은 rev를 보지 않아요.
- **중복 막기**: 같은 사람이 같은 `clientOpId`(64자까지)를 다시 보내면 처음 저장한 응답을 그대로 돌려줘요. 다시 시도해도 두 번 들어가지 않아요.
- 알림 한 건이 8000자를 넘으면 400 ("한 번에 너무 많이 바꿨어요.").

## WebSocket `/ws/maps/{id}`

연결할 때(핸드셰이크) 확인하는 것:

1. `Origin`이 `APP_BASE_URL`과 같아야 해요 (다른 사이트에서 로그인 쿠키로 붙지 못하게).
2. 로그인 세션이 있어야 해요 (없으면 401).
3. 그 관계도의 멤버(작성자·공동작업자)여야 해요 (없거나 볼 수 없는 관계도 404, 볼 수만 있으면 403). 보기만 하는 사람은 연결하지 않아요.
   - 운영자는 403이에요. 그 관계도의 작성자·공동작업자여도 같아요. 운영자는 모든 관계도를 볼 수 있지만 고치지 않아요 (POLICY 5장, 2026-12-10).
   - 놓친 연산 받기(`GET /api/maps/{id}/ops?after=`, 소켓의 `hello`)도 같은 규칙이에요. 멤버에서 빠진 사람은 열린 연결이 4403으로 끊기고, 같은 로그인으로 다시 붙거나 받을 수 없어요.

메시지:

| 방향 | 모양 | 뜻 |
|---|---|---|
| 서버 → | `{"t":"ready"}` | 연결됨 |
| → 서버 | `{"t":"hello","after":seq}` | 마지막으로 본 seq. 서버가 그 뒤 연산을 보내요 |
| 서버 → | `{"t":"replay","seq","reload","ops":[…]}` | 놓친 연산. 500개가 넘거나 빠진 게 있으면 `reload: true` → 화면을 다시 읽어요 |
| 서버 → | `{"t":"op","seq","type","by","clientOpId","snapshotId","data"}` | 누가 저장한 연산 (나 포함) |
| ↔ | `{"t":"drag","snapshotId","id","x","y"}` (+`by`) | 끄는 중 위치. 다른 멤버에게만, **저장하지 않아요** |
| 서버 → | `{"t":"who","users":[…]}` | 함께 편집 중인 사람 |
| ↔ | `ping` / `pong` | 화면이 20초마다. 45초 동안 아무것도 못 받으면 끊긴 것으로 봐요 |

- 끄는 위치: 화면은 1초에 10번 보내고, 서버는 연결마다 1초에 20번까지만 받아요(넘으면 버림). 좌표는 0.1 단위로 줄여요.
- 받는 메시지는 4KB까지, 90초 동안 아무것도 없으면 서버가 끊어요. 보내기가 5초 넘게 막히거나 쌓인 게 256KB를 넘는 느린 연결은 끊어요.

## 끊김과 다시 연결

- 화면은 1·2·4·8·10초 간격으로 다시 연결하고, `hello`에 마지막 seq를 넣어 놓친 연산만 받아요. 같은 seq는 한 번만 적용해요.
- 연결이 없는 동안 머리줄은 "연결 끊김 · 다시 연결하는 중…"이에요. **"저장됨"은 연결돼 있을 때만** 보여요.
- 핸드셰이크가 거절되면 `GET /ops?after=`로 이유를 물어봐요 (401 → 로그인 필요, 403/404 → 더 고칠 수 없음).

서버가 끊는 경우 (닫는 코드):

| 코드 | 언제 | 화면 |
|---|---|---|
| 4401 | 로그아웃, 세션 만료, 비밀번호 재설정, 탈퇴 | 로그인 상태를 다시 읽어요 |
| 4403 | 멤버에서 빠짐, 스스로 나감, (멤버가 아닌 사람에게) 비공개로 바뀜 | "이 관계도를 고칠 수 없게 됐어요" → 내용을 비우고 읽기 전용 |
| 4404 | 관계도 지움 (작성자 탈퇴, 운영자 강제 삭제 포함) | "관계도가 지워졌어요" |

`AccessChanged`, `AccountEnded` 이벤트와 세션 종료(`HttpSessionListener`)를 Hub가 받아서 끊어요. 이벤트는 커밋 뒤에 처리해요.

## 앞단 (Caddy)

- `deploy/caddy/Caddyfile`과 운영 설정에 `handle /ws/* { reverse_proxy … }`가 있어요. Caddy는 WebSocket을 그대로 넘겨요.
- **`APP_BASE_URL`은 사이트 주소와 정확히 같아야 해요** (예: `https://dev.example.com`). Origin 확인이 이 값을 써요. 로컬에서 Caddy를 443이 아닌 포트(예: 18080)로 띄우면, Tomcat이 `X-Forwarded-Proto: http`를 80번으로 보고 같은 주소 검사가 어긋나서 `APP_BASE_URL=http://localhost:18080`으로 맞춰야 했어요. 운영(443)에서는 맞아요.
- 확인: 로컬 compose(포트 18080)에서 Caddy 너머로 업그레이드 101, 브라우저에서 ready → who → replay까지 받았어요.

## 연결 목록과 늘릴 때

- 지금은 **서버 한 대의 메모리**에 관계도별 연결 목록을 둬요 (`Hub`). 서버를 다시 켜면 화면이 다시 연결해서 놓친 연산을 받아요. 저장은 DB에 있으니 잃는 건 없어요.
- 서버를 두 대 이상으로 늘릴 때는 **Postgres `LISTEN/NOTIFY`** 로 넓혀요:
  1. 연산을 커밋할 때 같은 트랜잭션에서 `NOTIFY map_ops, '<mapId>:<seq>'` (커밋돼야 전달돼요).
  2. 서버마다 연결 하나로 `LISTEN map_ops`를 듣다가, 자기에게 그 관계도 연결이 있으면 `map_op`에서 그 seq를 읽어 보내요 (NOTIFY 본문은 8000바이트 제한이라 id만 실어요).
  3. 끄는 위치는 저장하지 않으니 `NOTIFY map_drag`로 바로 넘기거나, 같은 관계도 연결을 한 서버로 모으는(sticky) 방법 중 고르면 돼요.
  4. 연결 끊기(`AccessChanged` 등)도 같은 채널로 알려요.
  새 인프라(Redis 등) 없이 지금 DB만으로 돼요. 이번에는 만들지 않았어요.

## 쌓이는 기록

- `map_op`는 연산마다 한 줄씩 계속 쌓여요. 다시 연결할 때 최근 500개만 쓰고 그보다 오래되면 화면을 다시 읽으니, **30일이 지난 연산을 지우는 정리 작업**을 다음에 넣기를 제안해요 (변경 기록 화면을 만들 때 보존 기간을 같이 정해요).

## 시험

- `./gradlew test`: `access/RoleMatrixTest`(역할 6가지 × 공개 상태 × 모든 REST 길), `live/SocketTest.socketAndReplayFollowRoles`(같은 역할로 연결·hello·빠진 멤버), `live/OpTest`(연산·충돌·중복·rev), `live/OpRaceTest`·`OpRacePostgresTest`(동시에 저장해도 seq가 빠지거나 겹치지 않음, Postgres는 Testcontainers), `live/SocketTest`(핸드셰이크 Origin·세션·멤버, 알림, 끄는 위치 제한, 다시 연결, 멤버 제외·나가기·비공개(멤버는 그대로)·로그아웃·재설정·탈퇴·지우기로 끊기), `AccessTest`(권한 표).
- Postman: `docs/api/stage5.postman_collection.json`.
- 부하: [load/README.md](load/README.md).
