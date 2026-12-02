# EconPulse Frontend

경제 용어 사전 사용자 화면과 관리자 화면. React + Vite + TypeScript + Tailwind CSS v4 + shadcn/ui(Radix),
React Router, TanStack Query를 사용한다.

## 실행

```bash
npm install
npm run dev      # http://localhost:5173, /api는 http://localhost:8080으로 프록시
npm run build    # 타입 검사 + 프로덕션 빌드(dist/)
npm run lint     # oxlint
```

백엔드는 저장소 루트에서 `./scripts/run-local.sh`로 8080 포트에 띄운다. 개발 서버는 Vite proxy로
`/api`를 백엔드에 넘기므로 백엔드에 CORS 설정을 추가하지 않는다. 운영 배포에서도 같은 origin
(리버스 프록시)으로 `/api`를 백엔드에 연결하는 것을 전제로 한다.

관리자 계정은 백엔드 기동 시 `ECONPULSE_ADMIN_EMAIL`·`ECONPULSE_ADMIN_PASSWORD`로만 생성된다.

## 화면

| 경로 | 화면 | 접근 |
|---|---|---|
| `/` | 검색창, 오늘의 용어, 최근 본 용어, 오늘의 인기 용어 | 공개 |
| `/terms?page=` | 전체 용어(이름순, 20개씩, 번호형 페이지 이동, 목록에서 바로 저장) | 공개, 저장은 로그인 |
| `/search?q=&page=` | 용어 검색 결과(검색어가 없으면 `/terms`로 이동) | 공개 |
| `/terms/:termId` | 용어 상세(핵심 정의, 상세 정의, 관련 뉴스, 북마크·내 메모) | 공개, 북마크는 로그인 |
| `/login`, `/signup` | 로그인, 회원가입 | 공개 |
| `/me/bookmarks` | 내 단어장 | 로그인 |
| `/admin/terms` | 용어 관리(테이블, 등록·수정 Sheet, 삭제 확인) | ADMIN |
| `/forbidden` | 권한 없음 안내 | 공개 |

## 구조

```text
src/
├── lib/api/          # fetch 래퍼(client), 엔드포인트, 응답 타입(docs/03-api-spec.md 기준), 오류 문구
├── lib/auth/         # token 저장소, AuthProvider(/me), useAuth
├── components/ui/    # shadcn/ui 스타일 기본 컴포넌트(토큰은 src/index.css)
├── components/       # 레이아웃, RequireAuth, EmptyState, ErrorState, Pagination
└── pages/            # 사용자·관리자 화면
```

## 인증 처리

- 로그인 응답의 `accessToken`과 만료 시각(`expiresIn`으로 계산)을 localStorage에 저장한다.
  만료된 token은 보내지 않는다. 백엔드는 공개 API라도 잘못된 token이 오면 401을 돌려주기 때문이다.
- `401 UNAUTHORIZED`를 받으면 token을 지우고 `/login?redirect=<원래 경로>`로 이동한다.
  로그인 성공 후 같은 사이트 내부 경로로만 돌아간다(open redirect 방지).
  로그인 실패(`401 INVALID_CREDENTIALS`)는 이동 없이 폼에 표시한다.
- `403`을 받거나 ADMIN 전용 화면에 USER로 들어오면 `/forbidden`으로 이동한다.

### 왜 localStorage인가, 그리고 XSS 트레이드오프

백엔드는 `Authorization: Bearer` 헤더만 받는 stateless JWT 서버이고 refresh token과 쿠키 발급이 없다.
이 계약 안에서 새로고침 후에도 로그인을 유지하려면 클라이언트가 token을 어딘가에 보관해야 한다.

- **선택 이유**: 백엔드 변경 없이 새로고침·여러 탭에서 로그인을 유지할 수 있고, 쿠키를 쓰지 않으므로
  CSRF 방어가 필요 없다. 탭 간 로그아웃도 `storage` 이벤트로 바로 맞춘다.
- **위험**: 페이지에서 임의 스크립트가 실행되는 XSS가 하나라도 생기면 공격자가 localStorage의 token을
  읽어 만료(기본 1시간)까지 사용할 수 있다. HttpOnly 쿠키라면 token 자체를 읽어 가는 것은 막을 수 있다.
- **완화**:
  - React 기본 이스케이프만 쓰고 `dangerouslySetInnerHTML`을 쓰지 않는다. 정의·뉴스 제목·메모는 모두 텍스트로 렌더링한다.
  - 외부 뉴스 링크는 `http(s)`만 허용하고 `rel="noopener noreferrer"`로 연다(`javascript:` URL 차단).
  - token 수명을 짧게(기본 1h) 유지하고, 만료 token은 저장소에서 지운다.
  - 서드파티 스크립트는 넣지 않는다(외부 리소스는 Pretendard 폰트 CSS뿐).
- **후속 개선**: 운영 배포 전 Content-Security-Policy 헤더를 적용하고, refresh token을 도입할 때
  HttpOnly·Secure·SameSite 쿠키 + 메모리 access token 방식으로 옮기는 것을 검토한다(`docs/15-backlog.md`).

## 알려진 제약

- 용어 목록 API(`GET /api/v1/terms`)에 수정일이 없어 관리자 테이블에 수정일 컬럼을 두지 않았다.
  상세 API에는 `updatedAt`이 있지만 공개 상세 조회는 인기 점수를 올리므로 관리자 화면에서 행마다 호출하지 않는다.
- 관리자 목록은 ACTIVE 용어만 보여 준다. 비활성 용어 조회·복구 API는 없다.
- 용어별 북마크 여부 API가 없어 상세 화면은 단어장 목록(100개씩)을 넘기며 `termId`를 찾는다.
  목록 화면의 '저장됨' 표시도 단어장 전체를 같은 방식으로 한 번 모아 쓴다. 목록에서는 저장만 하고,
  빼기는 메모 삭제 확인이 필요해 상세·단어장 화면에서 한다.
- 오늘의 용어는 서버 API 없이 고른다. 전체 용어 수를 먼저 받고 현지 날짜로 순번을 정해 1개를 불러온다
  (요청 2번). 같은 날에는 같은 용어가 보이지만, 용어가 추가·삭제되면 그날 용어가 바뀔 수 있다.
- 최근 본 용어는 이 브라우저의 localStorage(`econpulse.recentTerms`)에 용어 id·이름만 최대 8개 남긴다.
  계정과 연결되지 않으며 서버로 보내지 않는다. 상세 조회가 404면 기록에서 지운다.
