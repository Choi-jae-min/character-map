# 요청 본문 크기 상한

2026-12-09에 정했어요. 앱(Spring `BodyLimit` 필터)과 앞단 Caddy(`deploy/caddy/Caddyfile`, 운영은 `deploy/prod-site.sh`가 같은 조각을 import)는 같은 값을 써요.

## 사진은 어떻게 올라가나

- 화면(`frontend/src/App.tsx` `shrink`)이 사진을 긴 쪽 320px JPEG(품질 0.85)로 줄여요. 보통 수십 KB예요.
- `api.ts`의 `call(..., raw)`가 그 Blob을 **본문 그대로** 보내요: `PUT /api/snapshots/{id}/photo?name=…`, `Content-Type: image/jpeg`.
- **multipart도 base64도 아니에요.** 그래서 본문 크기가 곧 사진 크기이고, 따로 늘어나는 양이 없어요.
- 서버(`CardController.savePhoto`)는 `@RequestBody byte[]`로 받고, `OpService.photo`가 2,000,000바이트를 넘으면 거절해요.

## 정상 API의 최대 본문

| 요청 | 가장 큰 정상 본문 | 근거 |
|---|---|---|
| 사진 올리기 | 2,000,000바이트 | 한 장 상한 (사용자 결정 "2MB 그대로") |
| 연산 `POST /api/maps/{id}/ops` | 약 12KB | 가장 긴 칸은 인물 설명 2000자. 한글은 UTF-8로 3바이트라 6000바이트, JSON 이스케이프(`\uXXXX`, 6바이트)로 보내도 12,000바이트. 서버가 남기는 연산 기록도 8000자로 막아요 |
| 관계 일괄 입력 | 연산 하나 크기 | 화면이 글을 풀어서 **한 줄씩 연산**으로 보내요(`applyBulk`). 한 요청에 묶지 않아요 |
| 가입·로그인·재설정, 작품·관계도 만들기, 신고 사유(500자) | 2KB 안쪽 | 칸마다 길이 상한이 있어요 |

## 정한 값

| 경로 | 앱 | Caddy | 이유 |
|---|---|---|---|
| `PUT /api/snapshots/{id}/photo` | 2,000,000바이트 | `2MB` (Caddy는 10진수라 2,000,000) | raw body라 사진 상한과 같아요. 2,000,000바이트 사진은 통과, 1바이트라도 넘으면 413 |
| 그 밖의 모든 요청 | 64KiB (65,536) | `64KiB` | 가장 큰 정상 JSON(12KB)의 5배 넘게 여유. 화면 정적 파일·`/ws` 업그레이드는 본문이 없어요 |

- multipart로 바꾸게 되면 경계 문자열과 머리(수백 바이트)만큼, base64면 4/3배(2MB → 약 2.67MB)만큼 늘려야 해요. 지금은 둘 다 아니라서 늘리지 않았어요.

## 어떻게 막나

본문을 다 읽은 뒤 크기를 재지 않아요.

1. **Content-Length가 상한보다 크면** 본문을 한 바이트도 읽지 않고 413을 줘요. 응답에 `Connection: close`를 붙이고 바로 보내요(`flushBuffer`).
2. **Content-Length가 없으면(chunked)** 요청 스트림을 감싸서, 읽은 양이 상한을 넘는 순간 멈추고 413을 줘요. 상한 + 1바이트까지만 읽어요.
3. 이 필터는 보안 필터보다 먼저 돌아서, 로그인하지 않은 큰 요청도 같은 413을 받아요.
4. Caddy도 같은 값으로 앞에서 막아요. Content-Length가 크면 본문을 받지 않고 413, chunked는 읽다가 상한에서 끊고 413이에요. 백엔드까지 오지 않아요.

응답 (앱):

```json
{"type":"about:blank","title":"Content Too Large","status":413,"detail":"요청 본문이 너무 커요 (2000000바이트까지).","code":"TOO_LARGE"}
```

Caddy가 막으면 본문 없는 `413 Request Entity Too Large`(`Server: Caddy`)예요.

## 확인

### 앱: 자동 시험 `BodyLimitTest` (진짜 포트, Tomcat)

| 시험 | 결과 |
|---|---|
| `photoAtLimitPasses`: Content-Length 2,000,000 | 200, 다시 받으면 같은 바이트 |
| `chunkedPhotoAtLimitPasses`: chunked 2,000,000 | 200 |
| `photoOneByteOverIsRejected`: 2,000,001 | 413 `TOO_LARGE` |
| `hugeContentLengthRejectedBeforeReading`: Content-Length 500,000,000, 본문 안 보냄, 로그인 안 함 | 3초 안에 413 + `Connection: close`. 연산 API에 10,000,000도 413 |
| `chunkedOverLimitRejected`: chunked 2,000,010 사진, chunked 90KB JSON | 둘 다 413 `TOO_LARGE` |
| `largestNormalOpPasses`: 설명 2000자 + 뱃지 200자 연산 | 413이 아님 (정상 처리) |

### Caddy: 로컬 compose (`deploy/compose.yaml` + `docs/load/host.compose.yaml`, 새 백엔드 이미지)

```
docker build -t cm-backend:limit backend
BACKEND_IMAGE=cm-backend:limit docker compose -p cm-limit -f deploy/compose.yaml -f docs/load/host.compose.yaml up -d postgres backend-dev web-dev caddy
```

`http://localhost:18080`(앞단 Caddy)으로 curl, 2026-12-09:

```
1 CL 2000000      : 200 cl_sent=2000000           body={"photoVersion":1}
2 CL 2000001      : 413 server=Caddy cl_sent=0     (curl의 Expect: 100-continue에 Caddy가 본문을 받기 전에 413)
3 chunked 2000000 : 200                            body={"photoVersion":2}
4 chunked 2000001 : 413 server=Caddy
5 json 70KB CL    : 413 server=Caddy
6 json 70KB chunk : 413 server=Caddy
7 GET photo       : 200 size=2000000 cc=no-cache, private  (올린 바이트와 같음)
소켓으로 Content-Length 500,000,000 (본문·Expect 없이) → 413, 2ms, Server: Caddy
소켓으로 연산 API Content-Length 10,000,000 → 413, 1ms
정상: 화면 / 200, 연산 200, WebSocket 업그레이드 101
```

### Caddy: 운영 설정 (`prod-site.caddy`)

`deploy.sh prod`가 만드는 운영 사이트 조각은 `deploy/prod-site.sh`가 만들고, 맨 앞에 `import body_limits`가 있어요. dev와 **같은 조각**(`deploy/caddy/Caddyfile`의 `body_limits`)이라 경로·값이 따로 놀 수 없어요. `prod-site.caddy`는 그 `Caddyfile` 끝에서 `import`돼서 조각을 그대로 쓸 수 있어요.

확인: `bash deploy/test/caddy-check.sh` (CI의 "운영 Caddy 설정 확인"도 같은 것). 서버·AWS·SSM은 건드리지 않아요. 조각을 임시 폴더에 만들어 서버와 같은 자리(`/etc/caddy`, `/etc/caddy-generated`)에 놓고 `caddy:2`로 `caddy validate`를 돌린 뒤, 그 설정으로 Caddy를 띄워 가짜 백엔드(`deploy/test/stub.py`, 받은 바이트 수를 돌려줌) 앞에서 curl로 보내요. 본문은 `Expect:` 없이 끝까지 보내요.

로컬 결과, 2026-12-09:

```
caddy validate (http://prod.test)   : Valid configuration
caddy validate (prod.example.com)   : Valid configuration
photo PUT 2000000          : 200 received=2000000
photo PUT 2000001          : 413
ops POST 65536             : 200 received=65536
ops POST 65537             : 413
photo PUT chunked 2000000  : 200 received=2000000
photo PUT chunked 2000001  : 413
GET / 200, GET 사진 200, WebSocket 업그레이드 /ws/maps/1 101
```

`import body_limits`를 넣기 전에는 같은 시험에서 2000001·65537·chunked 2000001이 모두 200으로 백엔드까지 갔어요.

## 남은 것

- 운영 서버에는 다음 `deploy.sh prod` 때 들어가요. 이번 작업에서는 서버를 건드리지 않았어요.
- dev 서버의 Caddy는 다음 배포 때 `deploy.sh`의 `caddy reload`로 이 설정을 읽어요. 이번 작업에서는 서버를 건드리지 않았어요.
