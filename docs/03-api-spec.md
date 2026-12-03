# API Specification

## 1. 공통 규칙

- Base path: `/api/v1`
- 요청·응답: `application/json`
- 시간: UTC 기반 ISO 8601
- 페이징 기본값: `page=0`, `size=20`; 최대 `size=100`
- 검증 오류와 도메인 오류는 공통 오류 형식을 사용한다.
- 인증: 로그인으로 받은 access token을 `Authorization: Bearer <token>` 헤더로 보낸다.
  서버는 세션·쿠키를 사용하지 않는다. 인증·인가 규칙은 8절을 따른다.
- 공개 API에도 형식이 잘못되었거나 만료된 Bearer token을 보내면 `401 UNAUTHORIZED`다.
  클라이언트는 만료된 token을 보내지 않아야 한다.
- 모든 HTTP 응답은 `X-Request-Id` 헤더를 포함한다. `[A-Za-z0-9._-]{8,128}` 형식의
  클라이언트 값은 재사용하고, 없거나 잘못된 값은 서버 UUID로 대체한다.
- 성공·오류 응답 모두 같은 요청 ID를 사용하며 오류 JSON 구조에는 requestId 필드를
  추가하지 않는다. 운영 문의와 장애 보고에는 응답의 `X-Request-Id` 제공을 권장한다.

```json
{
  "code": "TERM_NOT_FOUND",
  "message": "Economic term was not found.",
  "timestamp": "2026-06-16T00:00:00Z"
}
```

## 2. API 목록

### Phase 2 구현 완료 API

| Method | Path | 권한 | 설명 |
|---|---|---|---|
| `POST` | `/api/v1/terms` | ADMIN | 용어 등록 |
| `GET` | `/api/v1/terms?query=&page=&size=` | 공개 | 페이징 기반 전체 조회 및 이름·별칭 검색 |
| `GET` | `/api/v1/terms/{termId}` | 공개 | 용어 상세 조회 |
| `PUT` | `/api/v1/terms/{termId}` | ADMIN | 용어 수정 |
| `DELETE` | `/api/v1/terms/{termId}` | ADMIN | 용어 비활성화 삭제 |

용어 쓰기 API는 token이 없거나 유효하지 않으면 `401 UNAUTHORIZED`, `USER` 역할이면
`403 FORBIDDEN`이다. 권한 검사는 요청 본문 검증보다 먼저 수행한다.

### Phase 3 구현 완료 API

| Method | Path | 설명 |
|---|---|---|
| `GET` | `/api/v1/news?page=&size=` | 수집된 뉴스 최신순 조회 |
| `GET` | `/api/v1/news/{newsId}` | 뉴스 상세 메타데이터 조회 |
| `GET` | `/api/v1/terms/{termId}/news?page=&size=` | ACTIVE 용어의 관련 뉴스 최신순 조회 |

Phase 3 핵심 흐름은 Fake Provider 수집부터 자동 매핑과 위 관련 뉴스 조회까지 실제 MySQL
E2E로 검증했으며 동일 입력 재실행 시 뉴스·매핑·응답 content가 중복되지 않는다.

### Phase 3 구현 완료 내부 API

| Method | Path | 설명 |
|---|---|---|
| `POST` | `/internal/api/v1/news/sync` | 조건부 활성화 뉴스 수집 작업 실행 |
| `POST` | `/internal/api/v1/mappings/rebuild` | 조건부 활성화 지정 뉴스 자동 매핑 재처리 |
| `POST` | `/internal/api/v1/news/{newsId}/term-mappings/auto` | 조건부 활성화 단일 뉴스 자동 매핑 |

### Phase 4 구현 완료 API

| Method | Path | 설명 |
|---|---|---|
| `GET` | `/api/v1/terms/popular?limit=10` | UTC 오늘의 일간 인기 경제용어 조회 |

Phase 4는 상세 조회 성공 기록, Redis 일간 집계와 위 공개 조회 API까지 완료했다.
Snapshot·과거 순위·스케줄러는 공개 API 계약 밖의 운영 개선 backlog다.

내부 API는 외부 공개 대상이 아니며 운영 환경에서 별도 인증 또는 네트워크 제한을 적용한다.
현재 `/internal/**`에는 JWT 인증을 적용하지 않는다(`docs/15-backlog.md`).

### 회원·단어장 API

| Method | Path | 권한 | 설명 |
|---|---|---|---|
| `POST` | `/api/v1/auth/signup` | 공개 | 회원가입(`USER`) |
| `POST` | `/api/v1/auth/login` | 공개 | 로그인, access token 발급 |
| `GET` | `/api/v1/me` | USER·ADMIN | 내 정보 |
| `GET` | `/api/v1/me/bookmarks?page=&size=` | USER·ADMIN | 내 단어장 목록 |
| `POST` | `/api/v1/me/bookmarks` | USER·ADMIN | 단어장에 용어 추가 |
| `GET` | `/api/v1/me/bookmarks/{bookmarkId}` | USER·ADMIN | 내 북마크 단건 |
| `PUT` | `/api/v1/me/bookmarks/{bookmarkId}` | USER·ADMIN | 메모 수정 |
| `DELETE` | `/api/v1/me/bookmarks/{bookmarkId}` | USER·ADMIN | 북마크 삭제 |

상세 계약은 8절과 9절을 따른다.

### Phase 5 운영 상태 endpoint

Actuator는 `/api/v1` 응답이나 공통 오류 형식으로 감싸지 않고 같은 애플리케이션 포트에서
기본 관리 응답을 사용한다.

| Method | Path | 설명 |
|---|---|---|
| `GET` | `/actuator/health` | 애플리케이션 전체 상태 |
| `GET` | `/actuator/health/liveness` | 프로세스 생존 상태 |
| `GET` | `/actuator/health/readiness` | MySQL·Redis 준비 상태 |
| `GET` | `/actuator/info` | 비민감 정보, 현재 빈 객체 가능 |

- 공개 health는 `show-details=never`로 component 상세와 접속·예외 정보를 노출하지 않는다.
- liveness group은 `livenessState`만 포함하고 MySQL, Redis, Naver에 의존하지 않는다.
- readiness group은 `readinessState`, `db`, `redis`를 포함한다. UP은 200, DOWN은 503이다.
- Naver Provider는 readiness에 포함하지 않으며 health 요청이 외부 API를 호출하지 않는다.
- web exposure는 `health,info`뿐이다. env, beans, configprops, heapdump, threaddump, loggers,
  mappings, scheduledtasks, conditions, metrics와 prometheus는 노출하지 않는다.
- Actuator endpoint는 익명 접근을 허용한다. 별도 management port와 네트워크 ACL은 아직 구현하지 않았다.

## 3. 주요 응답 계약

### 용어 등록·수정 요청

`POST /api/v1/terms`

요청:

```json
{
  "name": "기준금리",
  "definition": "중앙은행이 금융시장에 적용하는 기준이 되는 금리",
  "aliases": ["정책금리"]
}
```

용어명과 정의는 비어 있을 수 없고, 용어명과 별칭은 100자 이하여야 한다.
별칭은 저장 전에 trim, Unicode NFKC 정규화, 연속 공백 정리, 소문자 변환을
적용한다. 같은 용어 내부의 중복 별칭과 정규화 결과가 용어명과 같은 별칭은
저장하지 않는다.

응답: `201 Created`

`Location: /api/v1/terms/1`

```json
{
  "id": 1,
  "name": "기준금리",
  "definition": "중앙은행이 금융시장에 적용하는 기준이 되는 금리",
  "aliases": ["정책금리", "base rate"],
  "latestNewsCount": 0,
  "createdAt": "2026-07-14T00:00:00Z",
  "updatedAt": "2026-07-14T00:00:00Z"
}
```

### 용어 목록·검색

`GET /api/v1/terms?query=&page=&size=`

- `query`가 없거나 공백이면 ACTIVE 용어 전체를 반환한다.
- `query`가 있으면 정규화된 용어명과 정규화된 별칭을 DB 쿼리에서 검색한다.
- 기본값은 `page=0`, `size=20`이고 `size` 최대값은 100이다.
- `page < 0`, `size < 1`, `size > 100`, 숫자 타입 오류는 `400 INVALID_REQUEST`를 반환한다.
- 정렬은 용어명 오름차순, 동률이면 ID 오름차순이다.
- 같은 용어가 이름과 별칭에 동시에 매칭되어도 한 번만 반환한다.

```json
{
  "content": [
    {
      "id": 1,
      "name": "기준금리",
      "definition": "중앙은행이 금융시장에 적용하는 기준이 되는 금리",
      "aliases": ["정책금리"]
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

예: 이름 검색

`GET /api/v1/terms?query=기준&page=0&size=20`

```json
{
  "content": [
    {
      "id": 1,
      "name": "기준금리",
      "definition": "중앙은행이 금융시장에 적용하는 기준이 되는 금리",
      "aliases": ["정책금리", "base rate"]
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

예: 별칭 검색

`GET /api/v1/terms?query=base&page=0&size=20`

응답 구조는 이름 검색과 동일하다. 같은 용어가 이름과 별칭에 동시에 일치해도
`content`에는 한 번만 포함된다.

### 용어 상세

`GET /api/v1/terms/1`

```json
{
  "id": 1,
  "name": "기준금리",
  "definition": "중앙은행이 금융시장에 적용하는 기준이 되는 금리",
  "aliases": ["정책금리"],
  "latestNewsCount": 12,
  "createdAt": "2026-06-16T00:00:00Z",
  "updatedAt": "2026-06-16T00:00:00Z"
}
```

존재하지 않는 용어는 `404 TERM_NOT_FOUND`를 반환한다. Redis 인기 점수 증가는 향후 인기 검색어 단계에서 연결한다.

### 용어 수정

`PUT /api/v1/terms/1`

요청:

```json
{
  "name": "기준금리",
  "definition": "중앙은행의 정책금리",
  "aliases": ["정책금리", "base rate"]
}
```

응답: `200 OK`

```json
{
  "id": 1,
  "name": "기준금리",
  "definition": "중앙은행의 정책금리",
  "aliases": ["정책금리", "base rate"],
  "latestNewsCount": 0,
  "createdAt": "2026-07-14T00:00:00Z",
  "updatedAt": "2026-07-14T00:01:00Z"
}
```

### 삭제 정책

`DELETE /api/v1/terms/{termId}`는 행을 물리 삭제하지 않고 `INACTIVE`로 변경한다.
목록, 검색, 상세 조회는 `ACTIVE` 용어만 노출한다. 이미 `INACTIVE`인 용어에 대한
DELETE는 멱등적으로 `204 No Content`를 반환한다. 같은 이름 또는 별칭을 가진
`INACTIVE` 용어가 있어도 재등록은 허용하지 않는다.

응답: `204 No Content`

### 오류 예제

Validation 실패: `400 INVALID_REQUEST`

```json
{
  "code": "INVALID_REQUEST",
  "message": "name: must not be blank",
  "timestamp": "2026-07-14T00:00:00Z"
}
```

존재하지 않는 용어: `404 TERM_NOT_FOUND`

```json
{
  "code": "TERM_NOT_FOUND",
  "message": "Economic term was not found.",
  "timestamp": "2026-07-14T00:00:00Z"
}
```

중복 이름: `409 DUPLICATE_TERM_NAME`

```json
{
  "code": "DUPLICATE_TERM_NAME",
  "message": "Economic term name already exists.",
  "timestamp": "2026-07-14T00:00:00Z"
}
```

### 관련 뉴스 항목

```json
{
  "id": 10,
  "title": "한국은행 기준금리 동결",
  "summary": "정책 결정 배경을 설명한다.",
  "sourceName": "Example News",
  "sourceUrl": "https://example.com/news/10",
  "publishedAt": "2026-06-15T03:00:00Z",
  "matchType": "EXACT_NAME",
  "confidenceScore": 1.0
}
```

### 저장 뉴스 목록

`GET /api/v1/news?page=0&size=20`

- page 기본값은 0이며 0 이상이어야 한다.
- size 기본값은 20이며 1~100이어야 한다.
- 정렬은 `publishedAt DESC`, 발행 시각이 같으면 `id DESC`이며 클라이언트 sort는 지원하지 않는다.
- 정렬과 페이징은 Repository 쿼리에서 수행한다.
- 숫자 타입 오류와 범위 오류는 `400 INVALID_REQUEST`를 반환한다.

응답: `200 OK`

```json
{
  "content": [
    {
      "id": 10,
      "title": "한국은행 기준금리 동결",
      "summary": "통화정책 결정 배경을 설명한다.",
      "sourceName": "Example News",
      "sourceUrl": "https://example.com/news/10",
      "publishedAt": "2026-07-14T02:00:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

빈 목록도 `200 OK`를 반환한다.

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

잘못된 page 또는 size: `400 INVALID_REQUEST`

```json
{
  "code": "INVALID_REQUEST",
  "message": "Invalid request.",
  "timestamp": "2026-07-14T02:00:00Z"
}
```

### 저장 뉴스 상세

`GET /api/v1/news/10`

`newsId`는 양수여야 한다. 0, 음수, 숫자가 아닌 값은 `400 INVALID_REQUEST`를
반환하며 조회 서비스로 전달하지 않는다.

응답: `200 OK`

```json
{
  "id": 10,
  "title": "한국은행 기준금리 동결",
  "summary": "통화정책 결정 배경을 설명한다.",
  "sourceName": "Example News",
  "sourceUrl": "https://example.com/news/10",
  "publishedAt": "2026-07-14T02:00:00Z",
  "collectedAt": "2026-07-14T02:05:00Z",
  "createdAt": "2026-07-14T02:05:00Z",
  "updatedAt": "2026-07-14T02:05:00Z"
}
```

모든 시간은 UTC ISO 8601 형식이다. 목록과 상세 모두 `sourceUrlHash`와
`termMappings`를 노출하지 않으며 목록에는 수집·생성·수정 시각도 노출하지 않는다.

존재하지 않는 뉴스: `404 NEWS_NOT_FOUND`

```json
{
  "code": "NEWS_NOT_FOUND",
  "message": "News article was not found.",
  "timestamp": "2026-07-14T02:00:00Z"
}
```

### 오늘의 인기 경제용어

`GET /api/v1/terms/popular?limit=10`

- 주입된 UTC `Clock`의 오늘 날짜와 Redis 일간 key 날짜 기준을 동일하게 사용한다.
- `limit` 기본값은 10이고 범위는 1~100이다. 범위 밖 값과 숫자가 아닌 값은
  `400 INVALID_REQUEST`다.
- score는 오늘 누적 상세 조회 성공 횟수이며 score 내림차순, 같은 score는 Redis Store가 정한
  경제용어 ID 오름차순을 유지한다.
- Redis 상위 limit 범위에서 ACTIVE이며 MySQL에 존재하는 용어만 반환한다. 누락·비활성
  용어를 제외한 뒤 rank를 1부터 다시 부여하고 추가 Redis 후보를 조회하지 않으므로 결과가
  limit보다 적을 수 있다.
- 데이터가 없으면 `200 OK`와 빈 배열을 반환한다.
- Redis 장애는 `503 POPULAR_TERM_STORE_UNAVAILABLE`이며 내부 연결 정보는 노출하지 않는다.
- `PopularTermSnapshot` 저장·fallback·과거 조회를 사용하지 않는다.
- score는 검색어 제출 횟수가 아니라 공개 경제용어 상세 조회 성공 횟수다. 같은 사용자의
  반복 조회도 현재 단계에서는 요청마다 1회 집계한다.

```json
[
  {
    "rank": 1,
    "economicTermId": 1,
    "name": "기준금리",
    "description": "중앙은행이 금융기관과 거래할 때 기준이 되는 금리",
    "score": 42
  }
]
```

Redis 장애 응답:

```json
{
  "code": "POPULAR_TERM_STORE_UNAVAILABLE",
  "message": "Popular term service is temporarily unavailable.",
  "timestamp": "2026-07-20T08:00:00Z"
}
```

### 상세 조회 인기 기록

`GET /api/v1/terms/{termId}`의 기존 응답과 오류 계약은 유지한다. 양수 ID의 ACTIVE 용어
상세 결과 생성이 성공한 뒤 해당 `economicTermId`의 UTC 오늘 Redis score를 1 증가시킨다.
단 같은 클라이언트 IP(`getRemoteAddr`)가 같은 용어를 `view-dedup-window`(기본 30분) 안에
다시 조회하면 응답은 동일하게 200이지만 score는 증가하지 않는다. 세부 정책은
`docs/08-popular-term-policy.md`의 조회 중복 제거를 따른다.
미존재·INACTIVE 용어, 0 이하·문자열 ID와 상세 결과 생성 오류는 기록하지 않는다.

중복 제거 marker 또는 score 기록이 Redis unavailable이면 비민감 용어 ID만 포함한 warning을 남기고 상세 응답은
`200 OK`로 유지한다. 재시도, MySQL 임시 기록과 Snapshot fallback은 없다. 반면
`GET /api/v1/terms/popular`의 Redis 조회 실패는 계속 503이다.

기록하지 않는 공개 경로는 목록·검색 `GET /api/v1/terms`, 관련 뉴스
`GET /api/v1/terms/{termId}/news`, 인기 순위 `GET /api/v1/terms/popular`, 뉴스 조회다.
`POST /internal/api/v1/...` 내부 동기화·매핑 API도 기록하지 않는다.

## 4. 내부 뉴스 동기화

`POST /internal/api/v1/news/sync`

이 API는 외부 공개 대상이 아닌 운영자·내부 작업용 동기 실행 API다. 기본 설정
`econpulse.internal.news-sync.enabled=false`에서는 내부 Controller가 등록되지 않는다.
수집 서비스는 공개 read-through 조회에도 사용되므로 항상 등록되고 구성된 `NewsProvider` Port를 사용한다. Provider가 없으면 unavailable fallback을 적용한다. `local` profile은 local fixture용 `FakeNewsProvider`와 API를
활성화하며 환경변수 `ECONPULSE_INTERNAL_NEWS_SYNC_ENABLED`로 명시적으로 덮어쓸 수
있다. 운영 환경에서는 실제 Provider와 함께 별도 인증 또는 네트워크 제한이 필요하다.

요청:

```json
{
  "query": "기준금리",
  "page": 0,
  "size": 20,
  "sort": "RECENCY"
}
```

- query는 null, 빈 문자열, 공백 문자열일 수 없다.
- page는 0 이상, size는 1~100이다.
- sort는 `RECENCY` 또는 `RELEVANCE`만 허용한다.
- 알 수 없는 필드, 잘못된 enum, 잘못된 JSON은 `400 INVALID_REQUEST`다.
- API DTO는 Controller 경계에서 `NewsIngestionCommand`로 변환된다.

응답: `200 OK`

```json
{
  "fetched": 3,
  "created": 2,
  "updated": 1,
  "skipped": 0
}
```

동일 요청을 반복하면 정규화 URL SHA-256 해시 기준으로 기존 행을 재사용한다. 변경이
없는 기사는 `skipped`로 집계하며 뉴스 행 수는 증가하지 않는다. 외부 Provider 호출이
실패하면 저장을 시작하지 않는다.

Provider 오류 정책:

| Provider 오류 | HTTP | code |
|---|---:|---|
| 요청 제한, 시간 초과, 일시 장애 | 503 | `NEWS_PROVIDER_UNAVAILABLE` |
| 인증 실패, 잘못된 Provider 응답 | 502 | `NEWS_PROVIDER_BAD_RESPONSE` |

응답에는 API 키, Provider 원문 응답, 외부 라이브러리 예외명, stack trace, 재시도
가능 여부를 노출하지 않는다.

```json
{
  "code": "NEWS_PROVIDER_UNAVAILABLE",
  "message": "News provider is temporarily unavailable.",
  "timestamp": "2026-07-14T02:00:00Z"
}
```

초기 버전은 요청이 끝날 때까지 기다리는 동기 `200 OK` 방식이다. 작업 시간이
길어지면 별도 Job 리소스와 `202 Accepted` 방식으로 확장한다.

## 5. 단일 뉴스 내부 자동 매핑

`POST /internal/api/v1/news/{newsId}/term-mappings/auto`

특정 저장 뉴스 한 건을 현재 ACTIVE 경제용어 전체와 동기 비교하는 내부 API다. 요청
body는 사용하지 않는다. 기본 설정
`econpulse.internal.term-news-mapping.enabled=false`에서는 Controller Bean과 경로가
등록되지 않으며 요청은 404다. local에서도 환경변수
`ECONPULSE_INTERNAL_TERM_NEWS_MAPPING_ENABLED=true`로 명시적으로 활성화해야 한다.
뉴스 동기화·다중 ID rebuild 토글과 독립적이고 뉴스 수집 후 자동 호출하지 않는다.

- `newsId`는 1 이상의 정수다. 0, 음수, 문자열은 `400 INVALID_REQUEST`다.
- 뉴스가 없으면 `404 NEWS_NOT_FOUND`다.
- ACTIVE 용어만 별칭과 함께 조회하며 INACTIVE 용어는 평가하지 않는다.
- 한 번에 뉴스 한 건만 처리하며 전체 뉴스·날짜 범위 처리는 지원하지 않는다.
- Controller는 `AutoMapNewsCommand`를 만들고 Application 결과를 응답 DTO로 변환한다.

응답: `200 OK`

```json
{
  "newsArticleId": 15,
  "evaluatedTerms": 120,
  "matchedCandidates": 4,
  "created": 3,
  "updated": 0,
  "skipped": 1,
  "noMatch": 116
}
```

`evaluatedTerms = matchedCandidates + noMatch`이며
`matchedCandidates = created + updated + skipped`다. 같은 상태에서 재실행하면 기존
후보는 `skipped`가 되고 매핑 행 수는 증가하지 않는다. 조회와 모든 후보 저장은 하나의
트랜잭션이며 저장 실패 시 전체 작업을 롤백하고 결과를 반환하지 않는다.

초기 데이터 규모에서는 요청이 끝날 때까지 기다리는 동기 `200 OK` 방식이다. 활성 용어
증가로 처리 시간이 길어지면 비동기 Job 전환을 별도 설계한다. 현재 `202 Accepted`, Job,
전체 재처리와 스케줄러는 지원하지 않는다. 기능 토글은 인증을 대신하지 않으므로 운영에서는
인증 또는 네트워크 접근 제한이 필요하다.

## 6. 내부 매핑 재처리

`POST /internal/api/v1/mappings/rebuild`

기본 설정 `econpulse.internal.mapping-rebuild.enabled=false`에서는 Controller Bean이
등록되지 않는다. local profile에서도 환경변수
`ECONPULSE_INTERNAL_MAPPING_REBUILD_ENABLED=true`로 명시적으로 활성화해야 한다.
뉴스 동기화 토글과 독립적이며 뉴스 수집 완료 후 자동 호출하지 않는다. 이 설정은 인증을
대신하지 않으므로 운영에서는 인증 또는 네트워크 접근 제한이 필요하다.

요청:

```json
{
  "newsArticleIds": [10, 11, 12]
}
```

- 배열은 null 또는 빈 값일 수 없고 각 ID는 null이 아닌 양수여야 한다.
- 원본 요청 배열은 최대 100개다. 101개 이상은 `400 INVALID_REQUEST`다.
- 중복 ID는 허용하며 Application Command가 중복을 제거하고 ID 오름차순으로 처리한다.
- `requestedNewsCount`는 중복 제거 후 실제 요청 대상이 된 고유 뉴스 수다.
- 알 수 없는 필드, 문자열 ID, 타입 불일치와 잘못된 JSON은 `400 INVALID_REQUEST`다.
- 모든 요청 뉴스가 존재해야 한다. 하나라도 없으면 매핑 전에 전체 요청을
  `404 NEWS_NOT_FOUND`로 실패시키며 누락 ID 목록이나 내부 정보를 노출하지 않는다.
- `{}`, `all`, 기간 조건과 ID 없는 전체 뉴스 재처리는 지원하지 않는다.

응답: `200 OK`

```json
{
  "requestedNewsCount": 3,
  "processedNewsCount": 3,
  "activeTermCount": 20,
  "evaluatedPairCount": 60,
  "matchedCandidateCount": 5,
  "created": 3,
  "updated": 1,
  "skipped": 1,
  "unmatchedPairCount": 55
}
```

| 필드 | 의미 |
|---|---|
| `requestedNewsCount` | 중복 제거 후 요청된 뉴스 수 |
| `processedNewsCount` | 존재 검증 후 실제 처리한 뉴스 수 |
| `activeTermCount` | 각 뉴스와 비교한 ACTIVE 용어 수 |
| `evaluatedPairCount` | 매처를 실행한 뉴스·용어 조합 수 |
| `matchedCandidateCount` | 후보가 존재한 조합 수 |
| `created` | 신규 매핑 저장 수 |
| `updated` | 더 강한 근거로 갱신한 매핑 수 |
| `skipped` | 기존 동일·강한 근거를 유지한 수 |
| `unmatchedPairCount` | 후보가 없는 조합 수 |

`evaluatedPairCount = matchedCandidateCount + unmatchedPairCount`이며
`matchedCandidateCount = created + updated + skipped`다. 입력 및 Repository 순서와
무관하게 뉴스 ID, 용어 ID 오름차순으로 실행한다. 같은 요청을 반복하면 기존 행을
재사용해 `created=0`, `skipped` 증가가 예상되며 매핑 행 수는 증가하지 않는다.

API는 동기 `200 OK` 방식이고 부분 성공 응답을 제공하지 않는다. 예상하지 못한 실행 오류는
전체 호출을 실패시키지만 AutoMappingService의 개별 저장 트랜잭션 정책상 오류 전에
커밋된 저장을 호출 전체 단위로 되돌리는 계약은 아니다. 비동기 Job, 전체 재처리,
스케줄러는 아직 지원하지 않는다.

## 7. 용어별 관련 뉴스

`GET /api/v1/terms/{termId}/news?page=0&size=20`

- `termId`는 양수이며 공개 용어 상세와 동일하게 ACTIVE 용어만 조회한다.
- 미존재 또는 INACTIVE 용어는 `404 TERM_NOT_FOUND`다.
- page 기본값은 0이고 0 이상, size 기본값은 20이고 1~100이다.
- 클라이언트 정렬 입력은 지원하지 않는다.
- DB 정렬은 `NewsArticle.publishedAt DESC`, 동일 시각은 `NewsArticle.id DESC`다.
- 매핑이 없으면 `200 OK`와 빈 페이지를 반환한다.
- 최근 같은 용어명으로 성공한 동기화가 `econpulse.news.cache-ttl`(기본 `30m`) 안이면 DB만 조회한다.
- sync 기록이 없거나 만료됐거나 용어명이 바뀌면 현재 용어명으로 Provider를 호출하고, URL SHA-256 멱등 저장과 기존 matcher 기반 현재 용어 매핑 후 DB를 다시 조회한다. 0건 성공도 TTL hit가 된다.
- Provider 실패 시 성공 sync 시각은 갱신하지 않는다. 기존 매핑은 stale로, 없으면 빈 페이지로 반환하며 외부 상세는 노출하지 않는다.
- 동일 프로세스의 동일 용어 동시 miss는 용어별 JVM 잠금으로 한 번만 갱신한다. 다중 인스턴스 간 중복 호출은 허용될 수 있다.

응답:

```json
{
  "content": [
    {
      "id": 31,
      "title": "한국은행 기준금리 동결",
      "summary": "통화정책 결정 배경을 설명한다.",
      "sourceName": "example.com",
      "sourceUrl": "https://example.com/news/31",
      "publishedAt": "2026-07-15T02:00:00Z",
      "matchType": "EXACT_NAME",
      "confidenceScore": 1.0000,
      "matchedAt": "2026-07-15T03:00:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

`matchType`은 용어명 일치 `EXACT_NAME` 또는 별칭 일치 `ALIAS`다.
`confidenceScore`는 DB `DECIMAL(5,4)`를 `BigDecimal` JSON 숫자로 반환한다. JSON
표현에서 scale 4를 유지한다. `matchedAt`은 저장된 최종 매핑 시각을 UTC ISO 8601로
반환한다. 매핑 ID, URL hash, 엔티티 연관관계와 내부 생성·수정 시각은 노출하지 않는다.

빈 결과:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

## 8. 인증과 회원

### 인가 규칙

| 대상 | 규칙 |
|---|---|
| `POST /api/v1/auth/signup`, `POST /api/v1/auth/login` | 익명 허용 |
| `/api/v1/me`, `/api/v1/me/**` | `USER` 또는 `ADMIN` |
| `POST`, `PUT`, `PATCH`, `DELETE` `/api/v1/terms/**` | `ADMIN` |
| 그 외 `/api/v1/**`, `/actuator/health`, `/actuator/info`, `/internal/**` | 익명 허용 |

- 인증이 필요한데 token이 없거나 서명·issuer·만료 검증에 실패하면 `401 UNAUTHORIZED`다.
- 인증은 되었지만 역할이 부족하면 `403 FORBIDDEN`이다.
- 두 응답 모두 공통 오류 형식이며 실패 상세 사유(만료, 서명 오류 등)는 본문에 넣지 않는다.

`401 UNAUTHORIZED`:

```json
{
  "code": "UNAUTHORIZED",
  "message": "Authentication is required.",
  "timestamp": "2026-12-02T00:00:00Z"
}
```

`403 FORBIDDEN`:

```json
{
  "code": "FORBIDDEN",
  "message": "Access is denied.",
  "timestamp": "2026-12-02T00:00:00Z"
}
```

### Access token

- HS256 JWT. `sub`는 사용자 ID 문자열, `role`은 `USER` 또는 `ADMIN`, `iss`는 설정된 issuer다.
- 유효 기간은 `ECONPULSE_JWT_ACCESS_TOKEN_TTL`(기본 `1h`)이다. refresh token은 없다.
- 서명 키는 `ECONPULSE_JWT_SECRET`(32바이트 이상)이다. 비어 있으면 실행마다 임시 키를 만들어
  재시작 후 기존 token이 모두 무효가 된다.

### 회원가입

`POST /api/v1/auth/signup`

요청:

```json
{
  "email": "alice@example.com",
  "password": "password123",
  "nickname": "앨리스"
}
```

- `email`: 필수, 이메일 형식, 255자 이하. trim·소문자 변환 후 유일해야 한다.
- `password`: 필수, 8~72자.
- `nickname`: 필수, 50자 이하. trim 후 저장한다.
- 응답 `201 Created`, `Location: /api/v1/me`, 본문은 사용자 응답이다. 가입만으로 token을 발급하지 않는다.
- 이메일 중복은 `409 DUPLICATE_EMAIL`, 검증 실패는 `400 INVALID_REQUEST`다.

사용자 응답:

```json
{
  "id": 1,
  "email": "alice@example.com",
  "nickname": "앨리스",
  "role": "USER",
  "createdAt": "2026-12-02T00:00:00Z"
}
```

### 로그인

`POST /api/v1/auth/login`

```json
{
  "email": "alice@example.com",
  "password": "password123"
}
```

응답 `200 OK`:

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": {
    "id": 1,
    "email": "alice@example.com",
    "nickname": "앨리스",
    "role": "USER",
    "createdAt": "2026-12-02T00:00:00Z"
  }
}
```

- `expiresIn`은 초 단위다.
- 이메일 미존재와 비밀번호 불일치는 모두 `401 INVALID_CREDENTIALS`다.

```json
{
  "code": "INVALID_CREDENTIALS",
  "message": "Email or password is incorrect.",
  "timestamp": "2026-12-02T00:00:00Z"
}
```

### 내 정보

`GET /api/v1/me` → `200 OK`, 사용자 응답. token의 사용자가 더 이상 없으면 `404 USER_NOT_FOUND`다.

## 9. 단어장

모든 단어장 API는 token의 사용자 소유 북마크만 다룬다. 다른 사용자의 북마크 ID는
존재 여부를 숨기기 위해 `404 BOOKMARK_NOT_FOUND`로 응답한다.

북마크 응답:

```json
{
  "id": 5,
  "termId": 1,
  "termName": "기준금리",
  "termDefinition": "중앙은행이 금융시장에 적용하는 기준이 되는 금리",
  "termActive": true,
  "memo": "금통위 일정 확인",
  "createdAt": "2026-12-02T00:00:00Z",
  "updatedAt": "2026-12-02T00:00:00Z"
}
```

- `termActive`는 용어가 `ACTIVE`인지 나타낸다. 용어가 삭제(INACTIVE)되어도 북마크는 남는다.
- `memo`는 없으면 `null`이다.

### 추가

`POST /api/v1/me/bookmarks`

```json
{
  "termId": 1,
  "memo": "금통위 일정 확인"
}
```

- `termId`: 필수, 양수. `memo`: 선택, 500자 이하. trim 후 비어 있으면 `null`로 저장한다.
- 응답 `201 Created`, `Location: /api/v1/me/bookmarks/{bookmarkId}`, 본문은 북마크 응답이다.
- 미존재·INACTIVE 용어는 `404 TERM_NOT_FOUND`, 이미 추가한 용어는 `409 DUPLICATE_BOOKMARK`다.

### 목록

`GET /api/v1/me/bookmarks?page=0&size=20`

- page 0 이상, size 1~100. 범위 밖은 `400 INVALID_REQUEST`다.
- 정렬은 북마크 ID 내림차순(최근 추가 순)이다. INACTIVE 용어의 북마크도 포함한다.
- 응답은 공통 페이지 형식(`content`, `page`, `size`, `totalElements`, `totalPages`)이다.

### 단건·메모 수정·삭제

- `GET /api/v1/me/bookmarks/{bookmarkId}` → `200 OK`, 북마크 응답
- `PUT /api/v1/me/bookmarks/{bookmarkId}` 요청 `{"memo": "새 메모"}` → `200 OK`, 북마크 응답.
  `memo`가 `null`이거나 공백이면 메모를 지운다.
- `DELETE /api/v1/me/bookmarks/{bookmarkId}` → `204 No Content`
- 없거나 다른 사용자의 북마크는 `404 BOOKMARK_NOT_FOUND`다.

```json
{
  "code": "BOOKMARK_NOT_FOUND",
  "message": "Bookmark was not found.",
  "timestamp": "2026-12-02T00:00:00Z"
}
```

- 특정 용어의 북마크 여부만 조회하는 API는 없다. 클라이언트는 목록에서 `termId`로 찾는다.
