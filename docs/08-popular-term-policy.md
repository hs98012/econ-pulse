# 실시간 인기 용어 정책

## 범위

Phase 4 완료 범위는 Redis 실시간 일간 점수의 저장 경계, Redis 인기 ID를 ACTIVE MySQL
용어 정보에 결합하는 Application 조회, UTC 오늘의 공개 API와 공개 상세 조회 성공 기록이다.
MySQL Snapshot, 과거 조회와 스케줄러는 완료 범위 밖의 운영 개선 backlog로 분리하며
`docs/15-backlog.md`에서 관리한다.

## 저장 계약

- 자료구조: Redis Sorted Set
- key: `econpulse:popular-terms:v2:{UTC yyyy-MM-dd}`
- member: `Long.MAX_VALUE - economicTermId`를 19자리로 0패딩한 10진 문자열
  (`PopularTermRedisMember`, 예: ID 1 → `9223372036854775806`)
- score: 상세 조회 성공 횟수
- 기록: Lua 스크립트 한 번(`EVALSHA`)으로 `ZINCRBY`와 `PEXPIRE {7일}`을 원자적으로 실행
- TTL: 증가와 같은 스크립트에서 7일로 갱신한다. 증가와 TTL은 함께 적용되거나 함께 적용되지
  않으며 TTL 없는 일간 key를 남기지 않는다.

Application의 score는 `long`이다. Adapter는 Redis `Double`이 null, 비유한 값, 음수,
소수 또는 IEEE-754 최대 안전 정수 `9,007,199,254,740,991` 초과이면
`INVALID_DATA`로 거부한다. member가 19자리 ASCII 숫자가 아니거나 양수 ID의 보수가
아니어도(이전 10진 ID 형식 포함) 같은 손상 상태다. 오류 메시지에는 member 값을 넣지 않는다.

## 날짜와 순위

기록 날짜는 주입된 UTC `Clock`으로 계산한다. 조회는 명시적인 `LocalDate`와 1~100
limit을 요구한다. Redis에서는 필요한 limit만 `ZREVRANGE WITHSCORES`로 한 번 조회하고
rank는 1부터 부여한다.

### 결정 P-1: 동점 정렬은 key 전체 기준 (보수 0패딩 고정 폭 member)

순위는 key 전체를 기준으로 `score DESC, economicTermId ASC`이며 limit 경계에 걸린 동점에도
적용한다(`docs/01-product-requirements.md` 기능 요구사항 6). member가 고정 폭이라 사전순과
숫자순이 같고, ID의 보수라 그 순서가 뒤집힌다. 따라서 같은 score에서 `ZREVRANGE`가 쓰는
사전 역순이 곧 ID 오름차순이다. Adapter가 가져온 범위를 같은 기준으로 다시 정렬하는 것은
결과를 바꾸지 않는 방어 코드다.

이전에는 member가 10진 ID 문자열이라 Redis가 동점을 사전 역순으로 잘랐다. 그래서 limit 1에서
ID 1과 2가 동점이면 2, 1과 10이 동점이면 10을 반환했다. 9와 10은 우연히 맞았다. 이전 문서는 이를
"가져온 범위 안에서만 재정렬" 한계로 두었으나 근거를 남기지 않았다.

검토한 대안과 비교:

| | 경계 동점 추가 조회 | 합성 score `count × 2^20 − id` | 보수 0패딩 member (선택) |
|---|---|---|---|
| 조회 시 Redis 호출 | 경계 동점이 있으면 2회 | 1회 | 1회 |
| 기록 시 명령 | 변화 없음 | `ZADD NX`+`ZINCRBY`를 원자적으로 묶어야 함 | 변화 없음 |
| 동점 후보가 수천 개일 때 | 같은 score 안은 사전순이라 일찍 멈출 수 없어 동점 전체를 매 조회 전송·정렬 | O(log N + limit) | O(log N + limit) |
| 새 제약 | 없음 | ID 약 104만 미만, 일간 count 2^33 미만 | 없음 (long 전체) |
| 데이터 전환 | 불필요 | 필요 | 필요 (key v2) |

경계 동점 추가 조회는 데이터 형식을 바꾸지 않는 대신 하루 초반이나 트래픽이 적을 때처럼 score 1
동점이 많을수록 공개 조회마다 비용이 커진다. 합성 score는 정렬은 Redis에 맡기지만 기록 경로와
score 검증·복원이 복잡해지고 ID 범위가 제한된다. 보수 0패딩 member는 호출 수와 비용을 현재와 같게
유지하면서 정렬을 Redis에 맡긴다. 대가는 member 형식 전환과 redis-cli에서 member를 바로 읽기
어렵다는 점이다(ID = `9223372036854775807 - member`).

전환: 일간 key에 `v2`를 넣어 이전 형식과 섞이지 않게 한다. 이전 key는 읽지 않으며 7일 TTL로
만료된다. 공개 API는 UTC 오늘 key만 읽으므로 배포 당일 그 시점까지의 점수만 초기화된다.
구·신 버전이 함께 도는 배포 중에는 점수가 두 key로 나뉘고, 이전 버전으로 롤백하면 v2 기간 점수는
보이지 않는다. 중복 조회 marker key는 형식이 같아 영향이 없다.

## 장애와 책임 분리

Spring Data Redis 접근 오류는 연결 정보나 명령을 노출하지 않는
`PopularTermStoreException(UNAVAILABLE)`으로 변환한다. 향후 HTTP 계층은 이를 503 또는 별도
fallback 정책으로 연결할 수 있다.

### 기록 원자성과 응답 타임아웃 한계

이전에는 `ZINCRBY`와 `EXPIRE`를 따로 호출해, 그날 key를 처음 만든 증가에서 `EXPIRE`만 실패하면
점수는 반영되고 TTL 없는 key가 남았다. 이를 Lua 스크립트 하나로 묶었다. MULTI/EXEC 대신 Lua를
고른 이유는 왕복 1회이고, 스크립트가 새 score를 반환해 기존 score 검증을 그대로 쓸 수 있으며,
`SessionCallback`으로 연결을 묶을 필요가 없어서다. Redis 스크립트는 실패 시 롤백하지 않지만
같은 key에 유효한 인자로 실행하는 `ZINCRBY`·`PEXPIRE` 사이에 오류가 날 여지는 없다. key가 다른
자료형으로 손상된 경우 첫 명령 `ZINCRBY`가 실패하므로 아무것도 쓰지 않는다.

원자성은 Redis 안의 실행에만 적용된다. 스크립트가 Redis에 도착해 실행된 뒤 응답이 명령
타임아웃(`spring.data.redis.timeout`, 기본 2초) 안에 돌아오지 않거나 연결이 끊기면, 클라이언트는
실행 여부를 알 수 없어 `UNAVAILABLE`로 처리한다.

- 실제로 실행됐다면 점수와 TTL은 정상 반영된다. 집계 누락이나 TTL 없는 key는 없지만, warning
  로그와 `unavailable` 기록 지표가 실제보다 많이 잡힌다.
- 실행되지 않았다면 아무것도 쓰지 않는다. 중복 제거 marker는 이미 생성됐으므로 아래 "조회 중복
  제거"의 과소 집계 1건과 같다.
- 재시도하지 않으므로 어느 경우에도 이중 집계는 없다. 재시도를 도입하려면 요청 ID 기반 멱등
  처리가 먼저 필요하다.

Redis Sorted Set은 실시간 점수만 담당한다. 공개 API의 Redis 장애는
`503 POPULAR_TERM_STORE_UNAVAILABLE`로 변환하고 빈 배열이나 Snapshot으로 대체하지 않는다.
`PopularTermSnapshot`은 향후 특정 시점의
순위를 MySQL에 영속 보관하는 별도 책임이며 현재 서비스와 Adapter는 Snapshot
Repository에 의존하지 않는다. 미존재 용어 ID 유입·정리, Redis 만료 전 백업,
Snapshot 저장과 스케줄러는 후속 작업이다.

## 경제용어 정보 결합

`PopularTermQueryService`는 Redis에서 상위 limit개의 ID·score·순위를 먼저 조회한다.
결과가 비어 있으면 MySQL을 조회하지 않는다. ID가 있으면 ACTIVE 용어만 단일 `IN` 쿼리로
가져오고 aliases는 초기화하지 않는다. MySQL 반환 순서와 무관하게 Redis 순서를 기준으로
이름과 정의를 결합한다.

### 결정 P-2: 제외된 용어를 추가 후보로 보충하지 않음

Redis에만 존재하거나 INACTIVE인 ID는 Redis에서 삭제하지 않고 조회 결과에서 제외한다.
포함된 결과만 기준으로 rank를 1부터 다시 부여하며 score와 동점 순서는 Store 결과(결정 P-1)를
유지한다. 제외된 수만큼 추가 후보를 조회하지 않으므로 최종 결과가 요청 limit보다 적을 수
있다. 이 결정은 결정 P-1과 별개이며, 이전 문서에서 두 결정에 함께 쓰던 "선택지 A/B" 표기는
사용하지 않는다. Redis 장애는 기존 예외를 그대로 전달하고 Snapshot이나 MySQL 전체 목록으로
대체하지 않는다.

## 공개 API

`GET /api/v1/terms/popular?limit=10`은 Query Service가 주입된 UTC `Clock`으로 오늘을
계산한다. Controller는 날짜를 계산하거나 순서를 다시 정하지 않으며 Query Service에만
의존한다. limit 기본값은 10, 범위는 1~100이고 결과는 page wrapper 없는 배열이다.
미존재·INACTIVE 용어 제외 후 rank는 1부터 다시 계산한다. 인기 순위 조회 자체는 점수를
기록하지 않으며 Snapshot 저장·fallback·과거 조회도 수행하지 않는다.

## 상세 조회 성공 기록

현재 score의 의미는 검색어 제출 횟수가 아니라 ACTIVE 경제용어 공개 상세 조회 성공
횟수다. `GET /api/v1/terms/{termId}`에서 상세 Application 결과를 만든 다음 요청마다
`RecordTermSearchCommand`를 한 번 실행한다. 이름은 기존 계약 안정성을 위해 유지한다.

### 조회 중복 제거

같은 조회자가 같은 용어를 중복 제거 window(기본 30분) 안에 다시 조회하면 score를
올리지 않는다.

- 식별 기준: 인증·세션이 없으므로 컨트롤러가 `HttpServletRequest#getRemoteAddr()`를
  전달한다. `X-Forwarded-For`는 신뢰 프록시 설정이 없어 클라이언트가 위조할 수 있으므로
  사용하지 않는다. Application의 `ViewerKeyHasher`가 IP를 서버 비밀키 기반
  HMAC-SHA256 hex로 바꾼 viewer key만 Port에 넘기며 원본 IP를 Redis key나 로그에 남기지
  않는다. 키 없는 SHA-256은 IPv4 전체(약 43억 개)를 대입하면 원본 IP를 역산할 수 있어
  사용하지 않는다.
- 비밀키: `econpulse.popular-terms.viewer-key.secret`
  (`ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET`, Base64, 디코딩 후 32바이트 이상). 기본값이
  없으며 누락·Base64 오류·32바이트 미만이면 기동에 실패한다. 약한 해시나 공개된 기본 키로
  조용히 대체하면 역추적 문제가 되살아나므로 fail-fast한다. 설정 객체의 `toString`과 검증
  메시지는 키 값을 노출하지 않는다.
- 키 교체: 같은 IP의 viewer key가 바뀌므로 기존 marker는 다시 조회되지 않고 window(기본
  30분) 안에 만료된다. 교체 직전 window 안에 조회한 사용자가 교체 직후 다시 조회하면 용어당
  최대 1회 더 집계될 수 있다. 일간 Sorted Set은 용어 ID만 담으므로 영향이 없고 별도
  마이그레이션이나 이중 키 검증은 두지 않는다.
- Port: `TermViewDeduplicator.markFirstView(termId, viewerKey)`. 기존 `PopularTermStore`
  계약은 바꾸지 않는다. true일 때만 `PopularTermStore.increment`를 호출한다.
- Redis: `SET {prefix}:viewed:{termId}:{viewerKey} 1 NX PX {window}`. key에 날짜를 넣지
  않으므로 UTC 자정을 걸친 window 안의 재조회도 한 번만 집계한다.
- 설정: `econpulse.popular-terms.view-dedup-window`
  (`ECONPULSE_POPULAR_TERMS_VIEW_DEDUP_WINDOW`, 기본 `30m`, 0 이하는 기동 실패).
- 원자성: marker 생성과 score 증가 스크립트는 하나의 Redis 연산이 아니다. marker 생성 후 증가가
  실패하면 해당 조회 1건은 집계되지 않는다(과소 집계 허용). 이중 집계는 발생하지 않는다.
  marker는 증가 실패와 무관하게 window 동안 남으므로, 같은 조회자가 window 안에 다시 조회해도
  중복으로 판단해 복구되지 않는다. 실패가 없었어도 window 안 재조회는 집계되지 않으므로 순손실은
  조회자·용어·window당 1점이며, marker가 만료된 뒤 첫 조회부터 다시 집계된다.
- 한계: NAT·사내망처럼 IP를 공유하는 사용자는 한 명으로 집계된다. 역방향 프록시 뒤에
  배포하면 신뢰 프록시 설정 후 실제 클라이언트 IP를 넘기도록 바꿔야 한다. 인증이 생기면
  사용자 ID를 viewer key 원천으로 교체한다.

0 이하·문자열 ID, 미존재·INACTIVE 용어와 상세 결과 생성 실패는 기록하지 않는다.
목록·검색 `GET /api/v1/terms`, 관련 뉴스, 인기 순위 자체, 뉴스 조회와 내부 API도
기록하지 않는다.

기록의 `UNAVAILABLE`은 중복 제거 marker와 score 증가 어느 단계에서 발생해도 비민감 용어
ID만 포함한 warning 후 fail-open한다. 상세 API는
200과 기존 DTO를 반환한다. 저장소 손상과 예상하지 못한 RuntimeException은 숨기지 않으며
재시도나 MySQL fallback은 없다. 인기 순위 조회의 Redis 장애는 기존 503을 유지한다.
MySQL 읽기와 Redis 기록은 XA·Redis transaction으로 묶지 않으며 동시 증가는 증가 스크립트의
원자적 실행에 맡긴다.
