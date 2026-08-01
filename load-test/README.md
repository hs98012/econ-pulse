# EconPulse k6 부하 테스트

공개 조회 API의 기본 동작, 지속 부하, 순간 트래픽 증가를 검증하는 k6 시나리오입니다.
테스트는 데이터를 수정하지 않지만, 경제용어 상세 조회는 애플리케이션 정책에 따라 UTC
오늘의 Redis 인기 점수를 증가시킵니다.

## 준비

1. [k6](https://grafana.com/docs/k6/latest/set-up/install-k6/)를 설치합니다.
2. MySQL과 Redis를 포함해 EconPulse를 실행합니다.
3. 별도 터미널에서 부하 테스트 샘플 데이터를 생성합니다.

```bash
docker compose up -d
./scripts/seed-load-test-data.sh
./scripts/run-local.sh
```

기본 대상은 `http://localhost:8080`입니다. 다른 주소는 `BASE_URL` 환경변수로 지정합니다.
운영 환경이나 공유 데이터베이스를 대상으로 실행하지 마십시오.

## 실행

최소 동작과 응답 계약을 확인하는 smoke 테스트:

```bash
k6 run load-test/smoke.js
```

점진적으로 50 VU까지 증가시키는 일반 load 테스트:

```bash
k6 run load-test/load.js
```

짧은 시간에 200 VU까지 증가시키는 spike 테스트:

```bash
k6 run load-test/spike.js
```

다른 서버를 대상으로 실행:

```bash
BASE_URL=http://localhost:18080 k6 run load-test/load.js
```

smoke 테스트에서 특정 fixture를 사용하려면 양수 ID를 지정할 수 있습니다.

```bash
TERM_ID=1 NEWS_ID=1 k6 run load-test/smoke.js
```

검색어는 기본적으로 `부하테스트`이며 load 테스트에서 변경할 수 있습니다.

```bash
SEARCH_QUERY=금리 k6 run load-test/load.js
```

## 기본 시나리오

- `smoke.js`: 1 VU, 30초. 용어 검색·상세·관련 뉴스·인기 용어·뉴스 상세를 순차 확인합니다.
- `load.js`: 6분. 20 VU에서 50 VU까지 점진적으로 올려 읽기 트래픽을 혼합 실행합니다.
- `spike.js`: 2분 30초. 10 VU에서 200 VU로 급증시키고 상세·관련 뉴스·인기 조회를 병렬 호출합니다.

각 스크립트에는 HTTP 실패율, 응답시간, check 성공률 threshold가 있습니다. threshold를
넘으면 k6가 0이 아닌 종료 코드를 반환합니다.
