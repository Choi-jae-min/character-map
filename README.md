# 등장인물 관계도 메이커

웹소설 인물과 관계를 한 줄씩 적으면 관계도를 그려 주는 프로그램이에요.

- `backend/` : Spring Boot 4 (Java 17+, Gradle, H2 파일 DB)
- `frontend/` : React 19 + Vite + TypeScript, 관계도는 [React Flow](https://reactflow.dev), 자동 배치는 d3-force

## 문서

- [디자인 규칙](docs/DESIGN.md): 다크 모드, 글꼴 변수, 관계 색 직접 고르기, 인물 카드, 관계선
- [운영 정책](docs/POLICY.md): 크롤링 안 함, 직접 입력, 본문 저장 안 함, 사용자 이미지 업로드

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
3. 브라우저에서 http://localhost:5173 을 열어요.

## 입력 형식

| 적는 법 | 뜻 |
|---|---|
| `카엘 → 이서하 : 짝사랑` | 카엘이 이서하를 짝사랑 (화살표 한쪽) |
| `이서하 ↔ 이도윤 : 남매` | 서로 같은 관계 (화살표 양쪽) |
| `A - B : 소꿉친구` | 방향 없음 |
| `A → B : 스승 [적]` | 색을 직접 지정: [동료] [적] [연인] [가족] [기타] |
| `레아` | 관계 없는 인물만 추가 |

## 구조

```
backend/src/main/java/com/example/charactermap
├── domain/   Work(작품) → Snapshot(시점) → CharacterCard(인물 카드: 위치, 설명, 뱃지)
├── service/  MapService (저장·조회), SampleData (예시 데이터)
└── web/      MapController (REST API), Dtos

frontend/src
├── parse.ts          입력 글을 인물·관계로 해석
├── categories.ts     관계 종류와 색, 자동 분류 단어
├── layout.ts         새 인물 자동 배치 (d3-force)
├── api.ts            서버 호출
└── components/       RelationMap, PersonNode(인물 카드), RelationEdge(관계선), Sidebar
```

## API

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | /api/works | 작품 목록 |
| POST | /api/works | 작품 만들기 `{title}` |
| GET / PATCH | /api/works/{id} | 작품과 시점 목록 / 이름 바꾸기 |
| GET | /api/snapshots/{id} | 시점의 관계 글과 인물 카드 |
| PUT | /api/snapshots/{id}/text | 관계 글 저장 |
| PUT / DELETE | /api/snapshots/{id}/positions | 카드 위치 저장 / 초기화 |

## 진행 단계

1. 입력하면 자동으로 그려지는 관계도 ✅
2. 인물 카드·뱃지 직접 수정
3. 작품별 시점 관계도 (시즌 1 기준, 100화 기준 …)
4. 실제 작품으로 써보고 다듬기
