# 후속 Backlog

## 범위

EconPulse 1.0.0의 백엔드 MVP와 Phase 5 운영 준비 범위는 완료됐다. 아래 항목은 완료 범위와
섞지 않고 별도 제품·운영 결정, 보안 설계와 성능 측정 후 진행한다.

## 완료

- 회원가입·로그인과 JWT access token 인증(HS256, Spring OAuth2 Resource Server)
- `USER`·`ADMIN` 역할과 관리자 전용 용어 등록·수정·삭제
- 내 정보 조회(`GET /api/v1/me`)
- 회원별 단어장 CRUD(`/api/v1/me/bookmarks`)와 본인 소유 범위 제한
- 401·403 공통 오류 응답
- 환경 변수 기반 관리자 계정 bootstrap
- 사용자·관리자 웹 프론트엔드(`frontend/`)

## 회원·인증 후속

- 운영 내부 API(`/internal/**`) 인증과 네트워크 ACL
- refresh token과 access token 갱신·폐기 정책
- 회원 탈퇴
- 회원 정보(닉네임·비밀번호) 수정
- 비밀번호 재설정
- 로그인 시도 rate limiting
- 관리자 용어 목록용 비활성 용어 조회와 복구, 목록 응답의 수정일 노출
- 용어별 북마크 여부 조회(현재는 단어장 목록에서 `termId`로 찾음)

## 제품 확장

- 뉴스별 연결 경제용어 조회
- 전체·기간별 뉴스 재매핑
- 뉴스 수집 후 자동 매핑 orchestration
- 로그인 사용자·세션 기준 인기 조회 중복 제거 (현재는 클라이언트 IP 기준, `docs/08-popular-term-policy.md`)
- 신뢰 프록시 설정 후 `X-Forwarded-For` 기반 실제 클라이언트 IP 식별
- 과거 인기 순위 조회
- 대규모 contains 검색을 위한 prefix/FULLTEXT/전용 검색 대안 검토
- 큰 offset과 대규모 관련 뉴스의 cursor pagination 검토

## 운영 확장

- `PopularTermSnapshot` 저장 서비스와 보관 정책
- 뉴스 수집 스케줄러
- Spring Batch와 비동기 Job
- 실제 Naver credential smoke
- Prometheus Registry
- Grafana dashboard와 alert
- Docker image build·publish
- CD와 실제 서버·클라우드 배포
- Kubernetes manifest
- Dependabot과 CodeQL
- 비동기 MDC 전파, 분산 추적과 외부 로그 수집
- 수동 클린 환경 GitHub Actions workflow
- 필요 시 JPA persistence entity와 순수 domain model 분리 검토

현재 저장소에는 위 기능의 동작을 암시하는 임시 설정이나 Secret을 추가하지 않는다.
