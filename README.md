# EconPulse

경제용어 사전에 최신 뉴스를 연결하고 Redis 기반 일간 인기 경제용어를 제공하는
Spring Boot 백엔드입니다. EconPulse backend MVP와 Phase 5 핵심 운영 준비 범위는
완료됐습니다. 자동 테스트·CI와 로컬 클린 환경 재현까지 검증했으며, 실제 운영 배포와
외부 운영 인프라는 backlog입니다.

현재 버전은 `1.0.0`입니다. 이 표시는 MVP 범위 완료를 뜻하며 무중단 운영이나
production-ready 배포 환경을 보장한다는 의미는 아닙니다.

## 주요 기능

- 경제용어 CRUD, ACTIVE 목록·이름/별칭 검색과 상세 조회
- Provider-neutral 뉴스 수집, URL hash 기반 멱등 저장과 뉴스 목록·상세 조회
- Fake/Naver Provider Adapter, 순수 용어 매처와 멱등 자동 매핑
- 용어별 관련 뉴스 read-through 캐시와 최신순 공개 조회
- Redis UTC 일간 인기 점수, 상세 조회 기록과 인기 순위 공개 API
- Redis 기록 장애 fail-open과 인기 조회 장애 503 분리
- Actuator health·liveness·readiness, `X-Request-Id`, 구조화 로그
- Micrometer 핵심 메트릭, MySQL 실행계획 점검, GitHub Actions CI

## 기술 스택

- Java 17, Spring Boot 3.5.15, Gradle Wrapper 8.14.5
- Spring Web, Data JPA, Data Redis, Validation, Actuator, Micrometer Core
- MySQL 8.0, Redis 7, Flyway, Docker Compose
- JUnit 5, Testcontainers, MockWebServer, ArchUnit, Checkstyle, JaCoCo

## 아키텍처

기능 단위 `term`, `news`, `mapping`, `popular`, `global` 패키지 안에서 API → Application
→ Domain/Infrastructure 방향을 유지합니다. 외부 뉴스와 Redis는 Application Port 뒤의
Adapter로 연결하며, Application·Domain은 RedisTemplate과 Micrometer 타입에 직접
의존하지 않습니다. API는 JPA Entity를 반환하지 않습니다.

## 빠른 시작

필수 도구는 Java 17, 실행 중인 Docker와 Docker Compose plugin입니다.

```bash
git clone <repository-url> econ-pulse
cd econ-pulse
cp .env.example .env
./scripts/run-local.sh
```

`.env.example`에는 로컬 placeholder만 있으며 실제 Naver 자격 증명은 필요하지 않습니다.
인기 용어 중복 조회 판단용 HMAC 비밀키 `ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET`은
로컬에서 비워 두면 실행 스크립트가 실행마다 임시 키를 만들어 줍니다. 스크립트 없이 실행하거나
운영 환경에서는 `openssl rand -base64 32`로 만든 값을 직접 주입해야 하며, 없거나 32바이트
미만이면 애플리케이션이 기동하지 않습니다.
`run-local.sh`는 MySQL·Redis health를 기다린 뒤 local profile 애플리케이션을 foreground로
실행합니다. `Ctrl-C`로 애플리케이션을 종료하고 인프라는 volume을 보존해 종료합니다.

```bash
docker compose down
```

## 부하 테스트 샘플 데이터

MySQL과 Redis가 실행 중인 로컬 환경에서 다음 명령을 실행합니다.

```bash
./scripts/seed-load-test-data.sh
```

이 스크립트는 `local` 프로필과 명시적 opt-in 설정으로만 실행되며, 생성이 끝나면
애플리케이션을 종료합니다. 경제용어 1,000건(설명·별칭·ACTIVE 상태), 뉴스 3,000건,
용어별 관련 뉴스 2~5건과 UTC 오늘의 Redis 인기 점수를 생성합니다. 고정된 용어명,
원문 URL, 매핑 조합과 Redis member를 사용하므로 재실행 시 기존 데이터는 중복 생성하지
않으며 기존 Redis 점수도 덮어쓰지 않습니다. 실행 로그에는 전체 용어·뉴스·매핑과 오늘
인기 점수 member의 생성 전후 건수가 출력됩니다.

직접 실행할 때도 `dev` 또는 `local` 프로필에서만 Bean이 활성화됩니다.

```bash
./gradlew bootRun --args='--spring.profiles.active=dev --econpulse.load-test-data.enabled=true'
```

## Health 확인

```bash
curl -i http://localhost:8080/actuator/health
curl -i http://localhost:8080/actuator/health/liveness
curl -i http://localhost:8080/actuator/health/readiness
```

Readiness는 MySQL과 Redis를 포함하고 Naver는 포함하지 않습니다. 공개 Actuator endpoint는
`health`, `info`뿐이며 `/actuator/metrics`와 `/actuator/prometheus`는 노출하지 않습니다.

## 관련 뉴스 read-through 캐시

`GET /api/v1/terms/{termId}/news`는 ACTIVE 용어와 용어별 동기화 상태를 먼저 확인합니다.
같은 용어명으로 성공한 동기화가 TTL 안이면 DB 매핑 뉴스만 반환하고, miss 또는 만료이면
현재 용어명을 `NewsProvider` 검색어로 사용해 수집·멱등 저장·해당 용어 자동 매핑 후 DB를
다시 조회합니다. 기본 TTL은 30분이며 `ECONPULSE_NEWS_CACHE_TTL` 또는
`econpulse.news.cache-ttl`로 설정합니다. 0건도 성공 상태로 캐시됩니다.

Provider 실패 시 기존 매핑은 stale cache로 반환하고 없으면 빈 페이지를 반환합니다.
내부 수집·자동 매핑 API는 이 공개 기본 흐름의 선행 조건이 아니라 운영자 강제 동기화와
재처리용입니다. 같은 인스턴스의 동일 용어 동시 miss는 JVM 용어별 잠금으로 합치지만,
여러 애플리케이션 인스턴스 사이의 중복 Provider 호출까지 막는 분산 락은 제공하지 않으며,
잠금 레지스트리는 프로세스가 조회한 용어 수만큼 유지됩니다.

## 인기 용어 뉴스 사전 갱신 배치

기본값은 꺼짐입니다. 켜면 매일 `Asia/Seoul` 04:00에 Redis 일간 인기 순위에서 전날(UTC) 상위
N개(기본 50, 최대 100) 용어를 가져와 용어마다 read-through와 같은 갱신 로직을 호출합니다.
한 용어가 실패해도 다음 용어를 계속 처리하고, 끝나면 성공·실패·건너뜀(삭제·INACTIVE 용어)
개수와 실패 termId를 로그로 남깁니다. 전날 순위가 비어 있거나 Redis 조회에 실패하면 아무것도
호출하지 않습니다. read-through 캐시 동작은 그대로이며 배치는 캐시를 미리 데우는 역할만 합니다.

| 설정 | 환경 변수 | 기본값 |
| --- | --- | --- |
| `econpulse.news.popular-prefetch.enabled` | `ECONPULSE_NEWS_POPULAR_PREFETCH_ENABLED` | `false` |
| `econpulse.news.popular-prefetch.cron` | `ECONPULSE_NEWS_POPULAR_PREFETCH_CRON` | `0 0 4 * * *` |
| `econpulse.news.popular-prefetch.zone` | `ECONPULSE_NEWS_POPULAR_PREFETCH_ZONE` | `Asia/Seoul` |
| `econpulse.news.popular-prefetch.top-size` | `ECONPULSE_NEWS_POPULAR_PREFETCH_TOP_SIZE` | `50` |
| `econpulse.news.popular-prefetch.call-interval` | `ECONPULSE_NEWS_POPULAR_PREFETCH_CALL_INTERVAL` | `200ms` |

한계:

- 여러 인스턴스에서 켜면 인스턴스마다 배치가 실행됩니다. ShedLock 같은 분산 스케줄 잠금은
  범위 밖이므로 다중 인스턴스 환경에서는 한 인스턴스에서만 켜야 합니다.
- 배치와 사용자 요청의 read-through가 같은 용어를 동시에 갱신할 수 있습니다. 매핑 저장은
  멱등이라 데이터는 깨지지 않지만 Provider 호출이 한 번 더 일어날 수 있습니다.
- 순위 키가 UTC 날짜라서 KST 04:00 실행 시 "전날(UTC)"은 직전에 끝난 UTC 하루(KST 기준
  전전날 09:00 ~ 전날 09:00)입니다.
- 실행은 스케줄러 단일 스레드에서 순차 처리되며, 실패한 용어의 재시도는 하지 않고 다음 사용자
  요청의 read-through에 맡깁니다.

## Smoke test와 클린 재현

기존 개발 volume을 건드리지 않는 권장 검증은 다음과 같습니다.

```bash
./scripts/verify-clean-environment.sh
```

별도 Compose project·포트와 임시 저장소 복사본에서 빈 MySQL Flyway migration,
애플리케이션 readiness, Fake 뉴스 수집, 자동 매핑·관련 뉴스, 상세 조회·인기 순위,
재기동과 cleanup을 검증합니다. 쓰기 smoke를 공유 DB나 운영 서버에 실행하지 마십시오.

## 전체 검증

```bash
bash -n scripts/*.sh
docker compose config
./scripts/check.sh
git diff --check
```

`check.sh`는 Gradle test, Checkstyle, JaCoCo, ArchUnit과 MySQL·Redis Testcontainers 테스트를
포함합니다. CI는 main push, 모든 pull request와 수동 실행에서 같은 품질 기준을 검증하며
main push 기준 실제 성공을 확인했습니다.

## 문서

- [제품 요구사항](docs/01-product-requirements.md)
- [도메인 모델](docs/02-domain-model.md)
- [API 계약](docs/03-api-spec.md)
- [DB·Redis 스키마](docs/04-db-schema.md)
- [Phase별 개발 계획](docs/05-development-plan.md)
- [뉴스 Provider 계약](docs/06-news-provider-adapter-contract.md)
- [용어-뉴스 매칭 정책](docs/07-term-news-matching-policy.md)
- [인기 용어 정책](docs/08-popular-term-policy.md)
- [운영 Health](docs/09-operational-health.md)
- [운영 로깅](docs/10-operational-logging.md)
- [운영 메트릭](docs/11-operational-metrics.md)
- [DB 성능 분석](docs/12-database-performance.md)
- [CI 운영](docs/13-continuous-integration.md)
- [로컬·운영 실행 Runbook](docs/14-local-and-operational-runbook.md)
- [후속 Backlog](docs/15-backlog.md)

## 완료 상태와 backlog

Phase 0부터 Phase 5까지 완료했습니다. 완료 범위는 백엔드 MVP, 핵심 운영 관측,
자동 테스트·CI, DB 성능 점검과 로컬 클린 재현입니다. PopularTermSnapshot, 스케줄러,
실제 Naver credential smoke, Prometheus·Grafana, 이미지 배포·CD와 Kubernetes 등은
[후속 Backlog](docs/15-backlog.md)에 분리했습니다.
