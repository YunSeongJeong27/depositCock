# CLAUDE.md

**이 브랜치는 v2다** (`main`·`dev`, 2026-11-30부터).
v2 = 공구 판매자 한 명이 자기 PC에 설치해 앱처럼 쓰는 "밴드 댓글 주문 비서". 네이버 밴드 Open API로 공구 글 댓글을 읽어 주문을 집계하고 확인 댓글을 단다. 판매자마다 맞춤 세팅해 크몽에서 판다.
v1(입금콕 웹 서비스: 주문서 링크 + 입금 대조 + 픽업 체크)은 `v1/main`·`v1/dev` 브랜치로 옮겼다.

## 작업 전에 반드시
- `docs/v2/design.md`를 먼저 끝까지 읽는다. v2의 결정·사용자 원문·밴드 약관 판단·밴드 API 확인 내용·미결 사항이 전부 거기에 있다. 사진은 `docs/v2/images/`. 밴드 가이드 원문(받은 페이지 전부)은 `docs/v2/밴드API-가이드-원문.md`.
- 루트 `docs/design.md`와 `docs/점검기록-*.md`는 v1 문서다. 참고만 하고, 내용이 다르면 `docs/v2/design.md`가 우선이다.
- 결정이 바뀌거나 새 API 정보를 받으면 `docs/v2/design.md`를 고쳐서 커밋한다.

## 핵심 규칙
- 사용자: 윤성, 자바 웹 개발자. 모르면 모른다, 애매하면 애매하다고 말한다. 추측을 사실처럼 말하지 않는다. 확인하지 않은 것을 찾아온 사실처럼 말하지 않는다.
- "모르겠다"로 끝내지 않는다. 공개 자료(GitHub 공개 코드 등)로 끝까지 찾아보고, 그래도 못 찾으면 무엇을 어디서 못 찾았는지 말한다.
- 짧고 직접적으로. 핵심만. 사실과 판단을 구분해 표시한다. 사용자가 결정한 것은 다시 설득하지 않는다.
- 주어(누가·무엇을)를 빼지 않는다. "그쪽", "회사", "프로그램" 같은 가리킴 말 대신 이름을 쓴다 ("밴드 서버", "판매자 브라우저", "윤성님 맥북").
- "내 맥북"(사용자 PC)과 "Claude 클라우드 서버"(AI 작업 환경)를 구분해서 말한다. Claude 클라우드 서버에서는 `developers.band.us`·`openapi.band.us`가 막혀 있다. 밴드 API 실제 호출 확인은 사용자 맥북에서 한다.
- 사용자가 시키기 전에는 코드를 작성하지 않는다.
- `main`·`dev`에 직접 push하지 않는다. 최신 `dev`에서 작업 브랜치 → PR 대상은 `dev` → 사용자 머지. `main`은 사용자가 `dev`를 머지한다. v1을 고칠 때는 `v1/dev`에서 작업 브랜치 → PR 대상 `v1/dev` (`docs/v2/design.md` 14장).
- 비밀값(밴드 access token, API 키 등)은 커밋하지 않고 채팅·로그에도 남기지 않는다. 밴드 응답의 `next_params`에도 토큰이 들어 있다.
- 사용자가 금지한 기술은 없다. 더 나은 기술·기능이 있으면 쓴다 (2026-10-20 사용자).
- 문구 쓰는 법 (2026-10-26 사용자): 처음 쓰는 사람 기준으로 짧고 헷갈리지 않게. 쓸데없이 늘어진 괄호 설명은 쓰지 않고 꼭 필요한 짧은 표시만 괄호로 둔다 ("닉네임 (선택)"). 쉼표는 항목 나열에만. 무엇을·누가를 빼지 않는다.

## 기술 스택 (v2, 2026-12-02 구현)
Java 21, Spring Boot 3.5.6, Maven(Wrapper), Spring Data JPA, Lombok, Flyway, H2 파일 DB, React(Vite+TS), 패키지 `com.depositcock`, 모노레포(`backend/`, `frontend/`, `scripts/`).
판매자 PC 설치형: 서버는 `127.0.0.1:17080`에만 열리고 로그인이 없다. 설치 파일은 `scripts/build-app.sh`(jpackage)와 `.github/workflows/release.yml` (`docs/v2/design.md` 13-5-9).
실행·테스트: 백엔드 `cd backend && ./mvnw test`, 프론트 `cd frontend && npm run typecheck`, 개발 실행 `./mvnw spring-boot:run` + `npm run dev`. 자세한 건 README.md.
밴드 API는 Claude 클라우드 서버에서 막혀 있어 테스트는 가짜 밴드(`FakeBandApi`)로 한다. 실제 호출 확인 목록은 `docs/v2/design.md` 10-1.
