# EconPulse

경제·금융 용어를 조회하고, 각 용어와 관련된 최신 뉴스와 인기 순위를 함께 제공하는 Spring Boot 백엔드 서비스다.

외부 뉴스 Provider와 Redis를 애플리케이션 로직에서 분리하고, 뉴스 수집·저장·용어 매핑을 반복 실행해도 중복 데이터가 생기지 않도록 구성했다. 또한 캐시 장애나 외부 Provider 오류가 발생했을 때 기존 데이터로 서비스를 계속 제공할 수 있도록 예외 처리와 운영 상태 점검 기능을 추가했다.

## 주요 기능

- 경제·금융 용어 조회, 이름·별칭 검색
- 용어별 관련 뉴스 조회
- 외부 뉴스 수집 및 용어 자동 매핑
- URL hash 기반 뉴스 중복 저장 방지
- Redis 기반 일간 인기 용어 집계
- 관련 뉴스 read-through 캐시
- 외부 Provider 실패 시 기존 데이터 반환
- Actuator 기반 health / liveness / readiness 확인
- 구조화 로그와 요청 ID 추적
- GitHub Actions 기반 테스트 및 품질 검증

## 기술 스택

| 영역 | 기술 |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 3.5.15 |
| Database | MySQL 8.0 |
| Cache | Redis 7 |
| ORM / Migration | Spring Data JPA, Flyway |
| Test | JUnit 5, Testcontainers, MockWebServer |
| Quality | ArchUnit, Checkstyle, JaCoCo |
| Infra | Docker Compose, GitHub Actions |
| Monitoring | Spring Actuator, Micrometer |

## 구조

기능 단위로 `term`, `news`, `mapping`, `popular`, `global` 패키지를 나누고 API → Application → Domain / Infrastructure 방향으로 의존하도록 구성했다.

외부 뉴스 API와 Redis는 Application Port 뒤의 Adapter로 연결했다. Application과 Domain 계층이 특정 Provider나 Redis 구현에 직접 의존하지 않도록 하고, API에서도 JPA Entity를 그대로 반환하지 않는다.

```text
Client
  |
  v
API
  |
  v
Application
  |
  +--------------------+
  |                    |
  v                    v
Domain              Port
                       |
                +------+------+
                |             |
                v             v
              MySQL         Adapter
                              |
                      +-------+-------+
                      |               |
                      v               v
                    Redis        News Provider
```

## 개발하면서 해결한 문제

### 1. 외부 뉴스 Provider에 애플리케이션 로직이 직접 의존하지 않도록 분리

뉴스 수집 기능이 특정 외부 API 구현과 직접 연결되면 Provider를 변경하거나 테스트할 때 관련 로직까지 함께 수정해야 하는 문제가 있다.

이를 줄이기 위해 뉴스 조회를 `NewsProvider` 인터페이스 뒤로 분리하고, 실제 Naver Provider와 테스트용 Fake Provider를 각각 Adapter로 구현했다.

Application 계층에서는 어떤 외부 API를 사용하는지 알 필요 없이 동일한 인터페이스를 통해 뉴스를 요청한다. 외부 Provider 없이도 Fake Adapter를 사용해 뉴스 수집과 용어 매핑 흐름을 검증할 수 있도록 했다.

### 2. 같은 뉴스를 반복해서 수집할 때 중복 데이터가 생기는 문제

뉴스 API를 반복 호출하면 이미 저장된 기사가 다시 수집될 수 있다. 단순히 뉴스 제목만 비교하면 제목 수정이나 동일 제목 기사 때문에 안정적으로 중복을 판단하기 어렵다.

뉴스 원문 URL을 기준으로 hash를 생성하고 이를 이용해 동일한 뉴스가 반복 저장되지 않도록 했다.

용어와 뉴스의 자동 매핑 역시 같은 조합이 반복 생성되지 않도록 멱등하게 처리했다. 같은 수집 작업을 다시 실행해도 기존 데이터를 중복 생성하지 않는다.

### 3. 뉴스 조회 때마다 외부 API를 호출하는 문제

사용자가 같은 경제용어의 관련 뉴스를 반복 조회할 때마다 외부 Provider를 호출하면 응답 시간이 외부 API 상태에 영향을 받고 불필요한 호출도 늘어난다.

이를 줄이기 위해 용어별 뉴스 조회에 read-through 방식의 캐시 흐름을 구성했다.

```text
관련 뉴스 요청
      |
      v
동기화 상태 확인
      |
   +--+--+
   |     |
 fresh  miss / expired
   |     |
   v     v
 DB 반환  Provider 조회
            |
            v
       뉴스 저장 / 매핑
            |
            v
          DB 반환
```

같은 용어에 대해 최근에 성공적으로 동기화된 결과가 있으면 DB의 기존 매핑 뉴스를 반환하고, TTL이 만료된 경우에만 Provider에서 새 뉴스를 가져온다.

기본 TTL은 30분이며, 검색 결과가 0건인 경우도 정상적인 동기화 결과로 기록해 같은 요청이 반복해서 Provider를 호출하지 않도록 했다.

### 4. 외부 Provider나 Redis 장애가 전체 조회 실패로 이어지는 문제

외부 서비스 장애가 발생했다고 해서 이미 저장된 뉴스까지 조회할 수 없게 되는 것은 적절하지 않다고 판단했다.

Provider 호출에 실패했을 때 기존에 저장된 뉴스가 있으면 stale 데이터라도 반환하고, 기존 데이터가 없으면 빈 결과를 반환하도록 했다.

인기 용어 조회와 일반 용어 조회의 장애 범위도 분리했다. Redis에 조회 기록을 남기는 작업이 실패하더라도 일반 용어 상세 조회는 계속 동작하도록 fail-open으로 처리했다.

반면 인기 순위 자체를 조회할 때 Redis를 사용할 수 없는 경우에는 정상 결과처럼 응답하지 않고 오류를 구분해 반환한다.

### 5. 로컬 환경에서는 되지만 빈 환경에서 재현되지 않는 문제 방지

개발 중 사용하던 DB volume이나 기존 데이터가 남아 있으면 새 환경에서도 서비스가 정상적으로 시작되는지 확인하기 어렵다.

이를 확인하기 위해 별도 Docker Compose project와 임시 저장소를 사용하는 검증 스크립트를 만들었다.

클린 환경에서 다음 흐름을 순서대로 확인한다.

- 빈 MySQL에 Flyway migration 적용
- 애플리케이션 시작 및 readiness 확인
- Fake Provider를 통한 뉴스 수집
- 뉴스 자동 매핑
- 용어별 관련 뉴스 조회
- 상세 조회와 인기 순위 반영
- 애플리케이션 재시작
- 임시 환경 정리

기존 개발용 volume과 분리된 환경에서 실행해 이전 데이터에 의존하지 않는지도 확인한다.

## 테스트와 품질 확인

테스트에서는 외부 서비스와 DB를 단순 Mock으로만 대체하지 않고 실제 동작 조건에 가까운 환경도 함께 검증한다.

- MySQL / Redis Testcontainers
- 외부 HTTP 통신 MockWebServer
- JUnit 5
- ArchUnit 계층 의존성 검사
- Checkstyle
- JaCoCo
- GitHub Actions CI

전체 검증은 다음 명령으로 실행한다.

```bash
./scripts/check.sh
```

CI에서도 같은 테스트와 품질 검사를 실행한다.

## 부하 테스트용 데이터

로컬에서 데이터 양이 늘어난 상황을 확인할 수 있도록 샘플 데이터를 생성하는 스크립트를 두었다.

현재 생성 범위는 다음과 같다.

- 경제용어 1,000건
- 뉴스 3,000건
- 용어별 관련 뉴스 2~5건
- Redis 일간 인기 점수

고정된 용어명, URL과 매핑 조합을 사용해 스크립트를 다시 실행해도 기존 데이터가 중복 생성되지 않도록 했다.

```bash
./scripts/seed-load-test-data.sh
```

## 실행

Java 17과 Docker, Docker Compose가 필요하다.

```bash
git clone <repository-url> econ-pulse
cd econ-pulse

cp .env.example .env
./scripts/run-local.sh
```

`.env.example`에는 로컬 placeholder만 있으며 실제 Naver 자격 증명은 필요하지 않다.
인기 용어 중복 조회 판단용 HMAC 비밀키 `ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET`은
로컬에서 비워 두면 실행 스크립트가 실행마다 임시 키를 만든다. 스크립트 없이 실행하거나
운영 환경에서는 `openssl rand -base64 32`로 만든 값을 직접 주입해야 하며, 없거나 32바이트
미만이면 애플리케이션이 기동하지 않는다.

애플리케이션 실행 후 health 상태는 다음 endpoint에서 확인할 수 있다.

```text
GET /actuator/health
GET /actuator/health/liveness
GET /actuator/health/readiness
```

Readiness에는 MySQL과 Redis 상태를 포함하고 외부 뉴스 Provider 상태는 포함하지 않는다.

## 프로젝트 문서

세부 설계와 운영 기준은 별도 문서로 관리한다.

- `01-product-requirements.md` — 기능 요구사항
- `02-domain-model.md` — 도메인 모델
- `03-api-spec.md` — API 명세
- `04-db-schema.md` — DB·Redis 구조
- `06-news-provider-adapter-contract.md` — 외부 뉴스 Provider 계약
- `07-term-news-matching-policy.md` — 용어·뉴스 매핑 기준
- `09-operational-health.md` — Health 기준
- `10-operational-logging.md` — 로그 정책
- `12-database-performance.md` — DB 성능 점검
- `13-continuous-integration.md` — CI 구성
- `14-local-and-operational-runbook.md` — 실행 및 운영 방법
- `15-backlog.md` — 후속 개선 항목

## 인기 용어 뉴스 사전 갱신 배치

기본값은 꺼짐이다. 켜면 매일 `Asia/Seoul` 04:00에 Redis 일간 인기 순위에서 전날(UTC) 상위
N개(기본 50, 최대 100) 용어를 가져와 용어마다 read-through와 같은 갱신 로직을 호출한다.
한 용어가 실패해도 다음 용어를 계속 처리하고, 끝나면 성공·실패·건너뜀(삭제·INACTIVE 용어)
개수와 실패 termId를 로그로 남긴다. 전날 순위가 비어 있거나 Redis 조회에 실패하면 아무것도
호출하지 않는다. read-through 캐시 동작은 그대로이며 배치는 캐시를 미리 데우는 역할만 한다.

| 설정 | 환경 변수 | 기본값 |
| --- | --- | --- |
| `econpulse.news.popular-prefetch.enabled` | `ECONPULSE_NEWS_POPULAR_PREFETCH_ENABLED` | `false` |
| `econpulse.news.popular-prefetch.cron` | `ECONPULSE_NEWS_POPULAR_PREFETCH_CRON` | `0 0 4 * * *` |
| `econpulse.news.popular-prefetch.zone` | `ECONPULSE_NEWS_POPULAR_PREFETCH_ZONE` | `Asia/Seoul` |
| `econpulse.news.popular-prefetch.top-size` | `ECONPULSE_NEWS_POPULAR_PREFETCH_TOP_SIZE` | `50` |
| `econpulse.news.popular-prefetch.call-interval` | `ECONPULSE_NEWS_POPULAR_PREFETCH_CALL_INTERVAL` | `200ms` |

한계:

- 여러 인스턴스에서 켜면 인스턴스마다 배치가 실행된다. ShedLock 같은 분산 스케줄 잠금은
  범위 밖이므로 다중 인스턴스 환경에서는 한 인스턴스에서만 켜야 한다.
- 배치와 사용자 요청의 read-through가 같은 용어를 동시에 갱신할 수 있다. 매핑 저장은
  멱등이라 데이터는 깨지지 않지만 Provider 호출이 한 번 더 일어날 수 있다.
- 순위 키가 UTC 날짜라서 KST 04:00 실행 시 "전날(UTC)"은 직전에 끝난 UTC 하루(KST 기준
  전전날 09:00 ~ 전날 09:00)다.
- 실행은 스케줄러 단일 스레드에서 순차 처리되며, 실패한 용어의 재시도는 하지 않고 다음 사용자
  요청의 read-through에 맡긴다.

## 현재 상태

경제용어 조회, 뉴스 수집·매핑, Redis 인기 순위, read-through 캐시, 운영 상태 확인과 자동 테스트까지 구현했다.

현재 저장소의 범위는 백엔드 MVP와 로컬 환경에서의 운영 검증까지이며, 실제 배포 환경 구성과 Prometheus·Grafana, CD, Kubernetes 등은 후속 작업으로 분리해 두었다.
