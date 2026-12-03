# Database Schema

## 1. MySQL 8.0

모든 테이블은 `utf8mb4`, UTC 타임스탬프, `BIGINT` 자동 증가 기본 키를 사용한다. 실제 구현에서는 Flyway 마이그레이션으로 관리한다.

### `economic_terms`

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT |
| `name` | `VARCHAR(100)` | NOT NULL |
| `normalized_name` | `VARCHAR(100)` | NOT NULL, UNIQUE |
| `definition` | `TEXT` | NOT NULL |
| `status` | `VARCHAR(20)` | NOT NULL, INDEX |
| `created_at` | `DATETIME(6)` | NOT NULL |
| `updated_at` | `DATETIME(6)` | NOT NULL |

정규화 이름은 trim, Unicode NFKC, 연속 공백 정리, 소문자 변환을 적용한다.
`ACTIVE`와 `INACTIVE` 상태를 사용하며 API 삭제는 `INACTIVE` 전환이다. 같은
정규화 이름을 가진 `INACTIVE` 용어가 있어도 재등록하지 않는다.

### `economic_term_aliases`

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT |
| `economic_term_id` | `BIGINT` | NOT NULL, FK |
| `alias` | `VARCHAR(100)` | NOT NULL |
| `normalized_alias` | `VARCHAR(100)` | NOT NULL, UNIQUE |

별칭은 별도 테이블로 정규화한다. 같은 용어 내부 중복 별칭과 정규화 결과가
용어명과 같은 별칭은 저장하지 않는다. 가장 단순한 Phase 2 정책으로 별칭의
정규화 값은 전체 용어에서 유일해야 하며, `INACTIVE` 용어의 별칭도 재사용하지 않는다.

### `news_articles`

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT |
| `title` | `VARCHAR(500)` | NOT NULL |
| `summary` | `TEXT` | NULL |
| `source_name` | `VARCHAR(100)` | NOT NULL |
| `source_url` | `VARCHAR(1000)` | NOT NULL |
| `source_url_hash` | `BINARY(32)` | NOT NULL, UNIQUE |
| `published_at` | `DATETIME(6)` | NOT NULL, INDEX |
| `collected_at` | `DATETIME(6)` | NOT NULL |
| `created_at` | `DATETIME(6)` | NOT NULL |
| `updated_at` | `DATETIME(6)` | NOT NULL |

긴 URL은 SHA-256 해시로 유일성을 보장하고 원본 URL도 보존한다. utf8mb4 인덱스
길이 제한 때문에 원본 URL 문자열에는 직접 unique index를 두지 않는다.

`source_url` 저장 전 정규화 정책은 다음과 같다.

- 앞뒤 공백 제거
- URI 문법 검증
- scheme과 host 소문자화
- fragment 제거
- HTTP 80, HTTPS 443 기본 포트 제거
- query parameter 보존

정규화 URL의 UTF-8 바이트를 SHA-256으로 계산해 `source_url_hash BINARY(32)`에
저장한다. 같은 해시가 이미 있으면 신규 행을 만들지 않고 기존 행을 재사용한다.
기존 기사와 외부 응답의 title, summary, sourceName, sourceUrl, publishedAt이
다르면 갱신하고, 같으면 건너뜀으로 집계한다. `collected_at`은 재수집 시각으로
갱신한다. DB unique 충돌은 최종 안전장치이며 현재 정책은 수집 트랜잭션 실패다.

### `term_news_mappings`

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT |
| `economic_term_id` | `BIGINT` | NOT NULL, FK |
| `news_article_id` | `BIGINT` | NOT NULL, FK |
| `match_type` | `VARCHAR(30)` | NOT NULL |
| `confidence_score` | `DECIMAL(5,4)` | NOT NULL |
| `matched_at` | `DATETIME(6)` | NOT NULL |

유니크 인덱스는 `(economic_term_id, news_article_id)`, article FK 지원 인덱스는
`(news_article_id)`로 둔다. term 조건 조회와 count는 유니크 인덱스의 leftmost prefix를
사용하므로 같은 컬럼의 일반 인덱스를 중복 생성하지 않는다.

Application 입력 score는 0.0000~1.0000과 소수점 최대 4자리를 검증하고 scale 4로
정규화한다. 같은 조합이 없으면 생성하고, `EXACT_NAME > ALIAS` 우선순위 또는 같은
유형의 더 높은 score인 경우에만 기존 근거와 `matched_at`을 갱신한다. 동일·약한
근거는 기존 행과 `matched_at`을 유지한다. INACTIVE 용어는 매핑할 수 없다.

unique 제약은 최종 동시성 안전장치다. 현재 순차 요청은 멱등 처리하고 동시 신규 insert
충돌은 application 충돌 예외로 트랜잭션을 실패시킨다. 같은 트랜잭션에서 rollback-only
상태를 무시하고 재조회하지 않으며, 자동 재시도나 잠금은 운영 준비 단계에서 검토한다.

### `term_news_sync_statuses`

용어별 read-through 신선도를 뉴스의 `collected_at`과 분리해 저장한다. V3에서
`economic_term_id` UNIQUE/FK, `last_query VARCHAR(100)`,
`last_successful_synced_at DATETIME(6)`, 음수가 아닌 `last_result_count`, 생성·수정 시각을
추가한다. 검색 결과 0건도 성공 행을 저장하며 Provider 실패는 이 행을 갱신하지 않는다.
용어명과 `last_query`가 다르면 남은 TTL과 무관하게 miss다.

### `popular_term_snapshots`

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT |
| `economic_term_id` | `BIGINT` | NOT NULL, FK |
| `rank_position` | `INT` | NOT NULL |
| `score` | `DOUBLE` | NOT NULL |
| `snapshot_at` | `DATETIME(6)` | NOT NULL |

유니크 인덱스는 `(snapshot_at, economic_term_id)`와 `(snapshot_at, rank_position)`에 둔다.

### `users`

Flyway V4에서 추가한다.

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT |
| `email` | `VARCHAR(255)` | NOT NULL, UNIQUE(`uk_users_email`) |
| `password_hash` | `VARCHAR(100)` | NOT NULL |
| `nickname` | `VARCHAR(50)` | NOT NULL |
| `role` | `VARCHAR(20)` | NOT NULL |
| `created_at` | `DATETIME(6)` | NOT NULL |
| `updated_at` | `DATETIME(6)` | NOT NULL |

이메일은 trim·소문자 변환 후 저장하므로 UNIQUE 제약이 대소문자 무시 유일성을 보장한다.
`password_hash`는 BCrypt 해시이고 평문 비밀번호는 저장하지 않는다. `role`은 `USER` 또는 `ADMIN`이다.

### `term_bookmarks`

Flyway V4에서 추가한다.

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT |
| `user_id` | `BIGINT` | NOT NULL, FK → `users.id` |
| `economic_term_id` | `BIGINT` | NOT NULL, FK → `economic_terms.id` |
| `memo` | `VARCHAR(500)` | NULL |
| `created_at` | `DATETIME(6)` | NOT NULL |
| `updated_at` | `DATETIME(6)` | NOT NULL |

인덱스:

| 이름 | 컬럼 | 용도 |
|---|---|---|
| `uk_term_bookmarks_user_term` | `(user_id, economic_term_id)` UNIQUE | 같은 용어 중복 추가 방지, 동시 추가의 최종 방어선 |
| `idx_term_bookmarks_user_id` | `(user_id, id)` | 내 단어장 `id DESC` 페이징 |
| `idx_term_bookmarks_term_id` | `(economic_term_id)` | 용어 FK 조회 |

용어 삭제는 INACTIVE 전환이므로 FK에 `ON DELETE` 동작을 두지 않고 북마크를 유지한다.

삭제 정책은 뉴스와 용어를 기본적으로 물리 삭제하지 않는 방향으로 설계한다.
Phase 2 용어 삭제는 `economic_terms.status = INACTIVE`로 처리한다.

## 2. Redis 7 사용 방식

### 실시간 인기 검색어

- 키: `econpulse:popular-terms:v2:{UTC yyyy-MM-dd}` (v1 key는 읽지 않으며 7일 TTL로 만료)
- 자료구조: Sorted Set
- member: `Long.MAX_VALUE - EconomicTerm.id`를 19자리로 0패딩한 10진 문자열
  (예: ID 1 → `9223372036854775806`)
- score: 상세 조회 성공 누적 횟수인 비음수 안전 정수
- 기록: Lua 스크립트 한 번으로 `ZINCRBY`와 `PEXPIRE {7일}`을 원자적으로 실행
- 조회: `ZREVRANGE ... WITHSCORES`
- TTL: 증가와 같은 스크립트에서 7일로 갱신하며 TTL 없는 key를 남기지 않는다
  (`docs/08-popular-term-policy.md` 기록 원자성과 응답 타임아웃 한계)

### 상세 조회 중복 제거 marker

- 키: `econpulse:popular-terms:viewed:{economicTermId}:{HMAC-SHA256(secret, clientIp) hex}`
  (secret은 `ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET`, 저장하지 않음)
- 자료구조: String, 값 `1`
- 기록: `SET ... NX PX {view-dedup-window}` (기본 30분). 생성 성공일 때만 `ZINCRBY`한다.
- TTL: 최초 생성 시 window로 고정하며 재조회가 TTL을 연장하지 않는다.
- 원본 IP는 저장하지 않는다.

Redis에서 요청 limit만 `ZREVRANGE` 한 번으로 조회한다. 고정 폭 보수 member 덕분에 같은
score의 Redis 정렬(사전 역순)이 용어 ID 오름차순과 같으므로, limit 경계에 걸린 동점까지 key
전체 기준 score 내림차순·용어 ID 오름차순이 보장된다(`docs/08-popular-term-policy.md` 결정
P-1). Application Query가 ACTIVE MySQL 용어 정보를 한 번에 결합하고 미존재·INACTIVE ID를
제외한 뒤 rank를 재계산하며, 제외된 수만큼 보충 조회하지 않는다(결정 P-2).

### 운영 정책

- 실시간 Adapter는 Redis 장애를 `PopularTermStoreException(UNAVAILABLE)`으로 변환한다.
- 공개 ACTIVE 경제용어 상세 조회 성공만 UTC 오늘 key에 기록하며 같은 클라이언트 IP의
  window 안 재조회는 기록하지 않는다. 목록·검색,
  관련 뉴스, 인기 순위 자체와 내부 API는 기록하지 않는다.
- 인기 순위 조회 Redis 장애는 503이며 상세 조회 후 기록 장애는 warning을 남기고 상세
  응답을 유지하는 fail-open이다.
- `popular_term_snapshots` 저장, 과거 순위, 스케줄러, 만료 전 백업과 Snapshot fallback은
  Phase 4 완료를 막지 않는 운영 개선 backlog다.
- 테스트 키는 `econpulse:test:*` 네임스페이스를 사용하고 테스트 후 삭제한다.
- 여러 인스턴스의 동시 점수 증가는 Redis 원자 연산에 맡긴다.

## 3. Seed 및 테스트 데이터 정책

- Flyway 기본 마이그레이션에는 운영용 샘플 데이터를 넣지 않는다.
- 테스트 데이터는 테스트 코드 또는 테스트 전용 fixture에서 생성한다.
- 로컬 개발용 샘플 데이터는 `local` profile과 `econpulse.seed.enabled=true`가 명시된 경우에만 생성한다.
- `scripts/seed-local.sh`는 seed 실행 후 애플리케이션을 종료하며, 같은 정규화 이름이 이미 있으면 건너뛰어 재실행해도 중복 행을 만들지 않는다.
- 부하 테스트 fixture는 운영 데이터·Flyway와 분리된 `testdata` 패키지에 두고
  `dev` 또는 `local` profile과 `econpulse.load-test-data.enabled=true`가 모두 지정된
  경우에만 실행한다.
- `scripts/seed-load-test-data.sh`는 경제용어 1,000건, 뉴스 3,000건, 용어별 2~5개
  매핑과 UTC 오늘의 Redis Sorted Set 점수를 생성한 뒤 종료한다. 고정 용어명, URL,
  매핑 unique key와 Redis member를 사용해 재실행을 멱등적으로 처리하고 생성 전후 전체
  건수를 로그로 남긴다.
- 운영 환경에서 seed 기능이 자동 실행되지 않아야 하며, 실제 API 키나 외부 뉴스 데이터는 seed에 포함하지 않는다.

## 4. 검색 성능 검토

현재 검색 쿼리는 `status = ACTIVE` 조건과 `normalized_name LIKE '%query%'` 또는
`normalized_alias LIKE '%query%'` 조건을 함께 사용하고, `DISTINCT`와
`ORDER BY name ASC, id ASC`를 적용한다. leading wildcard 검색은 일반 B-tree
인덱스만으로 선택도가 크게 개선되지 않을 수 있다.

전체 성능 검토는 `scripts/analyze-query-plans.sh`로 수행한다. disposable local analysis
database에 경제용어 5,000개, 별칭 10,000개, 뉴스 20,000개와 매핑 50,000개 이상의
데이터를 idempotent하게 생성한 뒤 실행 계획을 출력한다. 명시적인 local 확인 값과
database 이름의 `analysis` 표기가 없으면 실행을 거부한다.

- ACTIVE 목록 조회와 페이징 정렬
- 정규화 이름 검색
- 정규화 별칭 검색
- `DISTINCT`로 인한 임시 테이블 또는 filesort 여부
- 불필요한 full table scan 여부

현재 마이그레이션에는
`economic_terms(status, name, id)`, `economic_terms(normalized_name)`,
`economic_term_aliases(normalized_alias)`, `economic_term_aliases(economic_term_id)`
인덱스가 있다. normalized name/alias 인덱스는 UNIQUE가 제공한다. V2는 동일 컬럼 조합의
중복 일반 인덱스 두 개를 제거했다. 세부 실행계획은 `docs/12-database-performance.md`에 있다.

2026-07-21 MySQL 8.0.46 재검토 결과:

- 성능 fixture: 경제용어 5,000개 이상, 별칭 10,000개 이상.
- ACTIVE 목록 쿼리: `idx_economic_terms_status_name_id`를 사용해 `status`, `name`, `id` 순서의 목록 페이징을 처리했다.
- 이름 검색 쿼리: `status` 인덱스로 ACTIVE 용어를 좁힌 뒤 별칭을 `economic_term_id` 인덱스로 조인했다. `LIKE '%perf-term-4999%'` 조건 때문에 `normalized_name` B-tree 인덱스는 검색 조건에 직접 활용되지 않았다.
- 별칭 검색 쿼리: 이름 검색과 같은 계획을 사용했고, `LIKE '%perf-alias-b-4999%'` 조건 때문에 `normalized_alias` B-tree 인덱스는 직접 활용되지 않았다.
- 이름/별칭 통합 검색은 `DISTINCT` 중복 제거를 위해 임시 테이블을 사용했다.
- 5,000개/10,000개 규모의 로컬 실행 시간은 약 11-14ms였고 신규 검색 인덱스의 개선 근거는 불충분하다.
- 향후 검색 규모가 커지면 prefix 검색 계약, full-text index, n-gram 보조 테이블, 또는 검색 엔진 도입을 별도 설계로 검토한다.

### 뉴스 최신순 조회 인덱스 검토

Phase 3 저장 뉴스 목록 쿼리는 `ORDER BY published_at DESC, id DESC`와 DB limit/offset
페이징을 사용한다. 현재 `idx_news_articles_published_at(published_at)` 보조 인덱스는
InnoDB에서 기본키 `id`를 함께 보유하고 MySQL 8.0은 역방향 인덱스 스캔을 지원한다.
20,000건 실행계획에서 page 0은 이 인덱스의 reverse scan으로 20행을 읽고 filesort가
없었다. offset 10,000은 optimizer가 table scan과 filesort를 선택했지만 동일 키를 다시
명시한 복합 인덱스는 중복이므로 추가하지 않는다. 큰 offset은 cursor pagination 계약을
별도 backlog로 검토한다.
