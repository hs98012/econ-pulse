# Product Requirements

## 1. 프로젝트 목표

EconPulse는 경제용어 사전을 기반으로 최신 경제 뉴스를 자동 수집·매핑하고, 사용자의 검색 행동을 Redis에 집계하여 실시간 인기 검색어를 제공하는 Spring Boot 백엔드 서비스다.

## 2. 사용자 가치

- 사용자는 경제용어의 정의와 관련 최신 뉴스를 한 화면에서 이해할 수 있다.
- 사용자는 현재 관심이 높은 경제용어를 실시간 순위로 확인할 수 있다.
- 운영자는 뉴스 수집과 용어 매핑 결과를 추적하고 재처리할 수 있다.
- 회원은 관심 있는 경제용어를 개인 단어장에 저장하고 메모를 남길 수 있다.
- 관리자는 경제용어를 등록·수정·삭제해 사전을 관리할 수 있다.

## 3. 범위

### 포함

- 경제용어 등록, 조회, 검색
- 뉴스 메타데이터 수집 및 조회
- 제목·요약의 용어 기반 자동 매핑
- 공개 경제용어 상세 조회 성공의 Redis UTC 일간 집계
- 오늘의 인기 경제용어 조회
- 이메일·비밀번호 회원가입과 로그인, JWT access token 기반 인증
- `USER`·`ADMIN` 역할 기반 인가와 관리자 전용 용어 쓰기
- 회원별 경제용어 단어장(북마크와 메모)
- 사용자 화면과 관리자 화면을 제공하는 웹 프론트엔드(`frontend/`)

### 범위 제외

- 댓글, 추천 등 단어장 외 개인화
- refresh token, 회원 탈퇴·정보 수정, 비밀번호 재설정, 소셜 로그인
- 회원가입이나 API를 통한 관리자 승격(관리자 계정은 환경 변수로만 생성)
- 내부 API(`/internal/**`) 인증(네트워크 제한 전제, `docs/15-backlog.md`에서 관리)
- 뉴스 원문 전체 재배포
- 머신러닝 기반 의미 분석

## 4. 기술 스택

Java 17, Spring Boot, Gradle, Spring Web, Spring Data JPA, MySQL 8.0, Redis 7, Lombok, Jakarta Validation, Docker Compose를 사용한다.

## 5. 기능 요구사항

1. 용어 검색은 이름과 별칭을 대상으로 하며 페이징을 지원한다.
2. 용어 상세 조회는 정의와 연결된 최신 뉴스를 제공한다.
3. 뉴스 수집은 외부 제공자와 분리된 어댑터를 통해 실행한다.
4. 자동 매핑은 일치 근거와 신뢰도 점수를 저장하며 중복 매핑을 만들지 않는다.
5. ACTIVE 경제용어의 공개 상세 조회 성공만 인기 점수에 반영한다. 같은 클라이언트 IP가 같은
   용어를 중복 제거 window(기본 30분) 안에 다시 조회하면 반영하지 않는다.
6. 인기 검색어는 점수 내림차순으로 반환하고 동점은 용어 ID 오름차순으로 정렬한다.

### 회원·권한

7. 회원가입은 이메일(대소문자 무시 유일), 8~72자 비밀번호, 50자 이하 닉네임을 받으며
   가입한 계정의 역할은 항상 `USER`다.
8. 로그인 성공 시 HS256 서명 access token(기본 유효 1시간)과 사용자 정보를 반환한다.
   이메일 미존재와 비밀번호 불일치는 같은 오류로 응답해 계정 존재 여부를 노출하지 않는다.
9. 용어 조회·검색, 관련 뉴스, 인기 용어, 뉴스 조회는 로그인 없이 사용할 수 있다.
10. 용어 등록·수정·삭제는 `ADMIN`만 할 수 있다. 미인증은 401, 권한 부족은 403이다.
11. 관리자 계정은 `ECONPULSE_ADMIN_EMAIL`·`ECONPULSE_ADMIN_PASSWORD`가 모두 설정된
    기동 시에만 한 번 생성하며, 같은 이메일이 있으면 역할이나 비밀번호를 바꾸지 않는다.

### 단어장

12. 로그인한 회원은 ACTIVE 용어를 단어장에 추가하고 500자 이하 메모를 남길 수 있다.
    같은 용어는 한 번만 추가할 수 있다.
13. 회원은 자신의 단어장만 조회·메모 수정·삭제할 수 있다. 다른 회원의 북마크는 존재하지
    않는 것과 같은 404로 응답한다.
14. 북마크한 용어가 이후 삭제(INACTIVE)되어도 북마크는 남고, 응답에 비활성 여부를 표시한다.

## 6. 비기능 요구사항

- API 오류는 일관된 JSON 형식과 적절한 HTTP 상태를 사용한다. 401·403도 같은 형식이다.
- 비밀번호는 BCrypt 해시로만 저장하고 로그에 token·비밀번호를 기록하지 않는다.
- 서버는 세션을 만들지 않는 stateless 인증을 사용한다.
- 외부 뉴스 장애가 용어 조회 API를 중단시키지 않아야 한다.
- 인기 검색 집계는 Redis 장애 시 경고를 기록하고 핵심 검색 응답은 유지한다.
- 모든 시간은 UTC로 저장하고 API에서는 ISO 8601로 표현한다.
- 뉴스 URL, 용어명, 매핑 쌍은 저장소 수준에서 중복을 방지한다.

## 7. 제품 성공 기준

- 용어 검색부터 관련 뉴스 조회까지 API 계약 테스트가 통과한다.
- 동일 뉴스 재수집 및 동일 매핑 재실행이 멱등적이다.
- 상세 조회 성공 직후 해당 용어가 인기 순위에 반영된다.
- Docker Compose 환경에서 MySQL과 Redis를 포함한 통합 테스트가 재현 가능하다.

## 8. 구현 상태

- Phase 2 경제용어 사전은 완료했다.
- Phase 3 뉴스 Provider, 멱등 수집·조회, 순수 문자열 매칭, 멱등 매핑, 단일 뉴스 자동
  매핑과 용어별 관련 뉴스 공개 조회를 완료했다.
- Fake Provider → 뉴스 저장 → 자동 매핑 → 공개 관련 뉴스 조회의 핵심 흐름과 반복 실행
  멱등성을 MySQL Testcontainers E2E로 검증했다.
- 실제 운영 Naver 자격 증명 smoke, 뉴스별 연결 용어 조회, 무제한·날짜 범위 재처리,
  비동기 Job과 스케줄러는 운영 개선 backlog다.
- Phase 4는 완료했다. Redis Sorted Set 기반 UTC 일간 용어 ID·상세 조회 횟수 저장 경계,
  원자적 기록, Redis 순위와 ACTIVE MySQL 용어 정보를 결합하는 Application 조회를 구현했다.
- UTC 오늘의 인기 경제용어 공개 API를 구현했다. ACTIVE 용어만 반환하며 Redis에만 있는
  ID와 INACTIVE 용어를 제외한 뒤 rank를 재계산하고, Redis 장애는 503으로 반환한다.
- 공개 경제용어 상세 조회 성공 후 해당 용어의 UTC 오늘 점수를 1 증가시키되, 같은 클라이언트
  IP가 같은 용어를 중복 제거 window(기본 30분) 안에 다시 조회하면 증가시키지 않는다.
  기록 Redis 장애는 상세 조회를 실패시키지 않는 fail-open이며 목록·검색·관련 뉴스·내부
  API는 기록하지 않는다.
- 로그인 사용자·세션 기준 중복 제거, MySQL Snapshot, 과거 순위와 스케줄러는 완료 범위 밖이며
  `docs/15-backlog.md`에서 관리한다.
- Phase 5는 완료했다. Actuator health·info와 liveness·readiness probe를 같은
  애플리케이션 포트에 추가했다. Readiness는 MySQL과 Redis를 필수 의존성으로 사용하고,
  liveness와 readiness 모두 Naver API를 호출하지 않는다.
- Micrometer 기반 뉴스 수집·Naver 호출·단일 뉴스 자동 매핑·Redis 인기 기록/조회 핵심
  Counter와 Timer를 구현했다. 메트릭은 내부 MeterRegistry에만 등록하고 web endpoint로
  노출하지 않는다. DB 인덱스·실행계획 점검과 GitHub Actions CI도 구현했다.
- GitHub Actions는 main push, 모든 pull request와 수동 실행에서 Java 17 Gradle Wrapper,
  전체 Testcontainers 테스트, Checkstyle, JaCoCo, ArchUnit, shell syntax와 Compose config를
  검증한다. read-only Token만 사용하고 운영 Secret이나 배포 권한은 사용하지 않는다.
- Phase 5 요청 추적을 구현했다. 모든 HTTP 응답은 안전한 `X-Request-Id`를 포함하고 동기
  요청 범위의 MDC와 구조화 완료·오류 로그가 같은 ID를 사용한다. 운영 기본 로그는 JSON,
  local은 requestId가 보이는 console pattern이다.
- 요청·응답 body, query string과 인증·쿠키·Provider 자격 증명은 기록하지 않는다.
  비동기 MDC 전파, 분산 추적과 로그 수집 인프라는 후속 backlog다.
- 별도 Compose project의 빈 MySQL·Redis에서 Flyway, readiness, Fake 뉴스·자동 매핑·관련
  뉴스·인기 순위 smoke와 재기동 cleanup을 검증했다. Phase 0부터 Phase 5까지의 백엔드 MVP와
  핵심 운영 준비 범위는 버전 1.0.0에서 완료했다.
- 회원·권한·단어장을 구현했다. Flyway V4로 `users`, `term_bookmarks`를 추가했고 JWT 인증,
  관리자 전용 용어 쓰기, 본인 소유 단어장 CRUD와 401·403 공통 오류 응답을 테스트로 검증했다.
