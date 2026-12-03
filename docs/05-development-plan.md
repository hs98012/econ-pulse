# Development Plan

## 진행 원칙

각 Phase는 이전 Phase의 성공 기준을 충족한 뒤 시작한다. 구현 중 API, 도메인, DB 계약이 바뀌면 관련 문서를 같은 변경에 포함한다.

## Phase 0. 하네스와 계약

상태: 완료.

### 작업

- 요구사항, 도메인, API, DB 문서 확정
- 검증·로컬 실행·DB 초기화 스크립트 준비
- Git 제외 규칙 설정

### 성공 기준

- 요구된 문서와 스크립트가 모두 존재한다.
- `bash -n scripts/*.sh`와 `./scripts/check.sh`가 빈 Gradle 저장소에서도 성공한다.
- 애플리케이션 코드는 생성하지 않는다.

## Phase 1. 프로젝트 및 인프라 기반

상태: 완료.

### 작업

- Java 17 Spring Boot Gradle 프로젝트 생성
- Spring Web, JPA, Validation, Lombok 의존성 구성
- Docker Compose에 MySQL 8.0과 Redis 7 정의
- 환경별 설정과 공통 오류 응답 구현

### 성공 기준

- `docker compose up -d`로 의존 서비스가 healthy 상태가 된다.
- `./gradlew test`와 `./gradlew build`가 성공한다.
- 애플리케이션이 로컬에서 기동하고 DB·Redis 연결 검증이 통과한다.

## Phase 2. 경제용어 사전

상태: 완료.

### 작업

- 완료: `EconomicTerm` 엔티티와 `EconomicTermAlias` 정규화 테이블 구현
- 완료: Flyway 초기 마이그레이션과 `ddl-auto=validate` 전환
- 완료: `/api/v1/terms` CRUD, 페이징 전체 조회·검색, 검증, 공통 오류 응답
- 완료: soft delete를 위한 `TermStatus`와 ACTIVE 전용 조회
- 완료: 서비스, repository, controller, ArchUnit 테스트와 Testcontainers MySQL 인프라
- 완료: API 계약 예제, seed/test data 정책, 검색 성능 검토 스크립트와 문서화

### 성공 기준

- 충족: 이름과 별칭 검색, 페이징, 상세 조회 계약 테스트가 통과한다.
- 충족: 중복 정규화 이름이 DB에서 차단된다.
- 충족: 중복 정규화 별칭이 DB에서 차단된다.
- 충족: API가 JPA 엔티티를 직접 노출하지 않는다.
- 충족: Flyway 마이그레이션과 MySQL 기반 통합 테스트가 통과한다.
- 충족: 문서와 구현의 Phase 2 API 계약이 일치한다.
- 충족: `./scripts/check.sh`와 `docker compose config`가 성공한다.

Phase 2 완료 기준은 이후 Phase에서도 회귀 테스트로 유지한다.

## Phase 3. 뉴스 수집과 자동 매핑

상태: 완료.

### 작업

- 완료: Spring/HTTP/provider DTO에 의존하지 않는 `NewsProvider` Port 정의
- 완료: `NewsSearchQuery`, `NewsSort`, `NewsProviderArticle`, `NewsSearchResult` 내부 모델 정의
- 완료: provider 오류를 표현하는 `NewsProviderException`, `NewsProviderErrorType` 정의
- 완료: 테스트와 로컬 개발용 in-memory `FakeNewsProvider` 구현
- 완료: `NewsIngestionService`, `NewsIngestionCommand`, `NewsIngestionResult` 구현
- 완료: 정규화 URL SHA-256 해시 기반 `NewsArticle` 멱등 저장과 갱신
- 완료: Fake Provider → 수집 서비스 → MySQL 저장 통합 테스트
- 완료: `NewsPageQuery` 검증과 공통 `PageResponse` 기반 저장 뉴스 목록 조회
- 완료: Repository의 `publishedAt DESC, id DESC` 최신순 DB 페이징
- 완료: 목록·상세 DTO, UTC `Instant` 변환, `NEWS_NOT_FOUND` 예외 처리
- 완료: 수집 서비스 → MySQL 저장 → 조회 서비스 통합 테스트
- 완료: `GET /api/v1/news`, `GET /api/v1/news/{newsId}` 공개 조회 API와 계약 테스트
- 완료: 기본 비활성화 `POST /internal/api/v1/news/sync` 동기 수집 API
- 완료: local 전용 Fake Provider fixture와 Provider 오류의 502/503 공통 오류 변환
- 완료: 내부 API → Fake Provider → 멱등 MySQL 저장 통합 테스트
- 완료: MockWebServer 기반 재사용 HTTP Adapter 계약 테스트와 외부 JSON fixture
- 완료: 요청·응답·HTML·HTTP 오류·timeout·연결 실패·비밀값 비노출 계약 문서화
- 완료: 공통 HTTP 계약을 만족하는 조건부 `NaverNewsProvider`, 전용 DTO·매퍼·timeout·오류 변환 구현
- 완료: MockWebServer → Naver Adapter → 수집 서비스 → MySQL 멱등 저장 통합 테스트
- 완료: `TermNewsMappingCommand`, 결과 모델과 CREATED/UPDATED/SKIPPED 멱등 저장
- 완료: EXACT_NAME > ALIAS 및 같은 유형의 score 향상만 허용하는 도메인 갱신 정책
- 완료: 비활성 용어 거부, UTC matchedAt, Repository와 MySQL 통합 테스트
- 완료: 엔티티 없이 `TermMatchTarget`과 `NewsMatchContent`를 받는 순수 `TermNewsMatcher`
- 완료: EXACT_NAME/ALIAS, 제목/요약, 긴 표현/사전순의 결정적 후보 선택과 고정 confidence score
- 완료: 공통 NFKC·공백·소문자 정규화, ASCII 영숫자 토큰 경계와 한 코드 포인트 별칭 제외 정책
- 완료: 최대 100개 고유 뉴스 ID 명령 검증과 저장 뉴스 일괄 조회
- 완료: 별칭을 함께 초기화하는 ACTIVE 용어 전체 조회와 뉴스 ID → 용어 ID 안정 순서
- 완료: 엔티티를 순수 입력으로 변환하고 기존 멱등 저장 서비스를 호출하는 `TermNewsAutoMappingService`
- 완료: 뉴스 한 건을 ACTIVE 용어 전체와 비교하고 모든 저장을 한 트랜잭션으로 묶는 `mapNews` Application 경계
- 완료: `@EntityGraph` 기반 ACTIVE 용어·별칭 일괄 조회와 단일 뉴스 결과 집계·롤백 검증
- 완료: 기본 비활성 단일 뉴스 내부 자동 매핑 API, 독립 기능 토글과 반복 호출 멱등성 검증
- 완료: 평가·후보·CREATED/UPDATED/SKIPPED·미일치 결과 집계와 MySQL 통합 테스트
- 완료: 기본 비활성 `POST /internal/api/v1/mappings/rebuild`와 API DTO·검증·공통 오류 응답
- 완료: 최대 100개 원본 ID, 중복 제거, 안정 순서와 반복 호출 멱등성의 MockMvc/MySQL 검증
- 완료: `GET /api/v1/terms/{termId}/news`와 match type·confidence score 공개 응답
- 완료: 발행시각 DESC, 뉴스 ID DESC의 DB 페이징과 Controller·Repository·MySQL 통합 테스트
- 완료: ACTIVE 용어 관련 뉴스 Application Query의 UTC matched time, 빈/마지막/범위 밖 페이지와 자동 매핑 재실행 중복 방지 검증
- 완료: Fake Provider → 멱등 뉴스 저장 → 단일 뉴스 자동 매핑 → 공개 관련 뉴스 조회 핵심 E2E와 재실행 멱등성 검증
- 완료: 공개 관련 뉴스 조회의 용어별 30분 TTL read-through 수집·현재 용어 자동 매핑·0건 캐시·stale fallback
- 완료: 용어명 변경 강제 refresh, Clock 기반 TTL 테스트와 동일 인스턴스 용어별 단일-flight 제어

### 성공 기준

- 충족: 같은 뉴스와 매핑 명령을 반복해도 중복 행이 생기지 않고 관련 뉴스 content도 중복되지 않는다. 동시 신규 매핑 충돌은 명시적 예외로 실패한다.
- 충족: 저장 뉴스와 용어별 관련 뉴스는 발행일과 ID 내림차순으로 DB 페이징 조회된다.
- 충족: 외부 제공자 Port와 Fake/Naver Adapter의 검색, 정렬, 페이징, 예외 모델과 수집 저장 테스트가 통과한다. 실제 자격 증명을 사용한 운영 smoke 검증은 backlog다.
- 충족: Fake Provider부터 뉴스 수집, 자동 매핑, 공개 관련 뉴스 조회까지 실제 MySQL E2E 테스트가 통과한다.

Phase 3 핵심 제품 흐름은 완료했다. 실제 운영 Naver 자격 증명 smoke, 뉴스별 연결 용어
조회, ID 없는 전체·날짜 범위 재처리, 비동기 Job,
Spring Batch와 수집 스케줄러는 완료 범위 밖이며 `docs/15-backlog.md`에서 관리한다.

## Phase 4. Redis 인기 검색어

상태: 완료.

### 작업

- 완료: Redis 타입과 무관한 `PopularTermStore` Port 및 ID·정수 score·rank 결과 모델
- 완료: UTC 날짜별 Sorted Set `ZINCRBY`, 제한 조회, 7일 TTL Redis Adapter
- 완료: key 전체 기준 score DESC·term ID ASC 동점 정책(고정 폭 보수 member, v2 key,
  `docs/08-popular-term-policy.md` 결정 P-1)과 손상 데이터 검증
- 완료: Redis 장애의 Application Port 예외 변환
- 완료: 실제 Redis Testcontainers의 날짜 분리·TTL·limit·동시 증가 검증
- 완료: Redis 순위 ID와 ACTIVE MySQL 용어의 단일 조회 결합, 누락·비활성 제외와 rank 재계산
- 완료: Redis·MySQL Testcontainers Application 조회 통합 테스트
- 완료: UTC 오늘의 공개 인기 용어 배열 API, limit 검증과 `/popular` 정적 라우팅
- 완료: Redis 장애의 `503 POPULAR_TERM_STORE_UNAVAILABLE` 공통 오류 변환
- 완료: Redis·MySQL Testcontainers 공개 API 통합 테스트
- 완료: 공개 ACTIVE 용어 상세 조회 성공 후 UTC 오늘 score 1 증가(같은 클라이언트 IP·용어는
  중복 제거 window 안에 1회, HMAC viewer key)
- 완료: 상세 조회 기록 Redis 장애의 warning 및 200 fail-open, 조회 API 장애의 503 분리
- 완료: 상세 조회 → Redis 기록 → 공개 인기 순위 Redis·MySQL E2E
- 완료: 목록·검색·관련 뉴스·내부 API 기록 제외 정책
- 완료: 고정 UTC Clock을 사용하는 상세 조회 → Redis 기록 → 공개 인기 순위 핵심 E2E
- backlog: `PopularTermSnapshot` 주기 저장, 과거 조회와 스케줄러
- backlog: 로그인 사용자·세션 기준 중복 제거 정책(클라이언트 IP 기준은 완료)

### 성공 기준

- 충족: 현재 독립 저장 경계에서 동시 상세 조회 기록 증가가 유실되지 않는다.
- 충족: 공개 오늘 순위의 limit, ACTIVE·미존재 필터링, rank 재계산과 Redis 장애 계약을 검증했다.
- 충족: 상세 조회 성공 횟수와 Redis score가 일치하고 기록 장애가 상세 응답을 중단하지 않는다.
- 충족: 목록·검색은 기록 대상이 아니며 상세 조회 기록 Redis 장애만 fail-open한다.
- 별도 backlog: 동일 시점 Snapshot 중복 방지와 보관 정책은 Snapshot 구현 시 결정한다.

Phase 4 핵심 성공 기준은 모두 충족했다. Snapshot·과거 조회·스케줄러는 완료 범위 밖이며
`docs/15-backlog.md`에서 관리한다.

## Phase 5. 통합 품질과 운영 준비

상태: 완료.

### 작업

- 완료: Spring Boot Actuator 도입과 health·info 제한 노출
- 완료: `livenessState` 전용 liveness와 MySQL·Redis를 포함하는 readiness 구성
- 완료: 공개 health 상세 비노출, UP 200·readiness DOWN 503 검증
- 완료: MySQL·Redis Testcontainers 상태, 비노출 endpoint와 기존 Controller 회귀 검증
- 완료: 요청 ID 검증·생성 Filter, MDC 요청 상관관계와 응답 `X-Request-Id`
- 완료: method·path·status·durationMs의 요청 완료 구조화 로그
- 완료: 예상 4xx 무 stack trace와 예상하지 못한 5xx 단일 stack trace 정책
- 완료: Redis fail-open·Provider 장애 안전 로그와 민감 정보 비노출 테스트
- 완료: 운영 기본 JSON/local 가독성 로그 설정과 운영 로깅 문서
- 완료: Micrometer 기반 핵심 비즈니스 메트릭 Port와 infrastructure Adapter
- 완료: 뉴스 수집 실행·fetched/created/updated/skipped 결과·처리 시간 메트릭
- 완료: 실제 Naver HTTP 호출 성공·제한된 오류 분류·처리 시간 메트릭
- 완료: 단일 뉴스 자동 매핑 실행·created/updated/skipped/no_match 결과·처리 시간 메트릭
- 완료: Redis 인기 기록 success/unavailable와 fail-open 유지 메트릭
- 완료: 인기 순위 조회 success/unavailable/failure·처리 시간과 기존 503 유지 메트릭
- 완료: high-cardinality 금지 tag 순회 테스트와 운영 메트릭 문서
- 완료: 주요 Repository의 실제 Hibernate SQL과 count query 확인
- 완료: 대표 데이터 기반 MySQL `EXPLAIN FORMAT=TREE`·`EXPLAIN ANALYZE`
- 완료: 경제용어 목록·contains 검색·뉴스 목록·관련 뉴스 실행계획 점검
- 완료: EntityGraph와 Hibernate statistics 기반 핵심 N+1·쿼리 수 점검
- 완료: 기존 전체 index와 UNIQUE/FK 지원 index의 중복·필요성 검토
- 완료: 중복 일반 index 두 개만 제거하는 최소 Flyway V2 migration과 schema 검증
- 완료: 로컬 전용 분석 스크립트와 DB 성능 운영 문서
- 완료: 단일 verify Job의 GitHub Actions `CI` workflow
- 완료: main push·모든 pull request·수동 실행 trigger와 동시 실행 취소
- 완료: Ubuntu·Java 17·Gradle Wrapper 8.14.5 및 공식 Wrapper validation
- 완료: MySQL·Redis Testcontainers 전체 테스트, Checkstyle·JaCoCo·ArchUnit 자동 검증
- 완료: shell syntax·Compose config·patch whitespace 검증과 최소 read-only Token 권한
- 완료: 성공·실패 report artifact 7일 보관과 CI 운영 문서
- 완료: main push 기준 GitHub Actions 실제 원격 성공 확인
- 완료: 별도 Compose project·포트·임시 저장소 복사본 기반 클린 환경 재현
- 완료: 빈 MySQL 전체 Flyway 적용, schema validation과 동일 DB 재기동 검증
- 완료: readiness polling과 health·Actuator 비노출 핵심 smoke test
- 완료: Fake 뉴스 수집·멱등 자동 매핑·관련 뉴스와 인기 점수 HTTP 검증
- 완료: 임시 애플리케이션 PID·container·network·volume 안전 cleanup
- 완료: local·test·운영 설정 책임, 환경변수 예제와 실행 runbook
- 완료: 명시적 opt-in Compose project 범위 DB·Redis 초기화 절차
- 완료: 전체 구현·테스트·설정·문서 링크와 Phase 성공 기준 최종 점검
- 완료: 백엔드 MVP·Phase 5 운영 준비 범위를 프로젝트 버전 1.0.0으로 확정
- backlog: 제품·운영 확장은 `docs/15-backlog.md`에서 완료 범위와 분리해 관리

### 성공 기준

- 충족: 별도 Compose project의 빈 MySQL·Redis에서 전체 기동·smoke·재기동·cleanup이
  한 번에 재현된다.
- 충족: 핵심 API와 뉴스 재수집 멱등성, Redis 기록 fail-open·조회 503 장애 시나리오가
  자동 테스트로 검증된다.
- 충족: health·logging·metrics, DB 성능 점검과 main push 성공 CI가 문서화됐다.
- 충족: 비밀값 없는 설정 예제와 로컬·운영 실행 및 장애 대응 절차가 문서화됐다.

Phase 0부터 Phase 5까지 완료했다. 현재 결과는 백엔드 MVP와 핵심 운영 준비 범위의
완료이며 실제 운영 배포, 자동 배포와 외부 운영 인프라까지 완료됐다는 의미는 아니다.
후속 범위는 `docs/15-backlog.md`를 따른다.

## Codex 검증 명령어

모든 작업 후:

```bash
bash -n scripts/*.sh
./scripts/check.sh
```

Docker Compose 파일이 추가된 뒤:

```bash
docker compose config
```

로컬 기동 검증이 필요한 변경:

```bash
./scripts/run-local.sh
```

데이터 초기화는 일반 검증이 아니다. 대상 project의 MySQL·Redis 개발 데이터를 삭제해도
될 때만 `ALLOW_DATA_RESET=true COMPOSE_PROJECT_NAME=<project> ./scripts/reset-db.sh`로
명시적으로 실행한다. 전체 클린 재현은 기존 volume 대신
`./scripts/verify-clean-environment.sh`의 격리 project를 사용한다.

실행하지 못한 명령은 누락하지 말고 원인과 함께 작업 결과에 기록한다.
