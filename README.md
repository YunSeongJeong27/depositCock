# 입금콕 v2 — 밴드 댓글 주문 비서

공구 판매자 한 명이 **자기 PC에 설치해서 쓰는 프로그램**입니다.
판매자의 네이버 밴드 공구 글 댓글을 밴드 Open API로 읽어 **누가 어떤 상품을 몇 개** 주문했는지 자동으로 집계하고,
확인 댓글을 만들어 두었다가 판매자가 확인하면 밴드에 답니다. 통장 거래내역을 올리면 입금자를 주문과 대조하고, 수령까지 체크합니다.

- 기준 문서: [`docs/v2/design.md`](docs/v2/design.md) (결정·밴드 API·약관 판단·미결 사항)
- 밴드 API 가이드 원문: [`docs/v2/밴드API-가이드-원문.md`](docs/v2/밴드API-가이드-원문.md)
- v1(입금콕 웹 서비스: 주문서 링크) 코드는 `v1/main`·`v1/dev` 브랜치에 있습니다. 루트 `docs/design.md`·`docs/점검기록-*.md`는 v1 문서입니다.

## 기능

| 구분 | 기능 |
|---|---|
| 밴드 연결 | 판매자 밴드 계정으로 받은 토큰을 [설정]에 붙여넣기 → 연결 확인 (방식 B, 설계 4장) |
| 공구 등록 | 밴드 고르기 → 공구 글 고르기 → 번호별 상품·용량·가격 + **자동 인식 문구** (예: 양념게장 / 양념개장 / 양게) |
| 주문 방법 안내 | 밴드 공구 글에 붙일 "댓글에 번호와 수량을 적어 주세요" 문구를 만들어 복사 |
| 댓글 집계 | 1분마다(설정에서 바꿈) 새 댓글을 가져와 상품·수량을 읽음. "1번 2개", "양게 1개 간장 1개", "양념게장 3키로"(→ 3KG 상품 1개, 1.5KG 상품만 있으면 2개), 취소·수정 댓글 반영. 애매한 댓글은 "확인 필요"로 두고 판매자가 정함 |
| 주문 | 구매자 1명 = 주문 1건. 댓글이 바뀌면 주문도 따라 바뀜. 입금 확정·수령·직접 고친 주문은 자동으로 안 바꾸고 "댓글과 다름" 표시 → [댓글대로 맞추기] |
| 확인 댓글 | 주문 확인·취소 확인·입금 확인 문구를 구매자별로 만들어 둠 → 판매자가 [보내기] → 밴드 호출 간격을 지켜 하나씩 달기 → [밴드에서 지우기] |
| 입금 대조 | 거래내역 엑셀·CSV·PDF 업로드, 은행별 헤더(컬럼)명, 자동 매칭·추천·확인 필요(1시간 규칙은 댓글 시각 기준), 입금자 별칭 (v1 그대로) |
| 정리 | 수령 체크, 주문 정리표 엑셀, 공구 마감·댓글 원문 지우기·공구 삭제 |

## 기술 스택

| 영역 | 기술 |
|---|---|
| Backend | Java 21, Spring Boot 3.5.6, Spring Data JPA, Lombok, Flyway, Apache POI, PDFBox, Maven Wrapper |
| Frontend | React 18, Vite, TypeScript, React Router |
| DB | H2 파일 DB (판매자 PC 데이터 폴더) |
| 설치 파일 | JDK `jpackage` (맥 `.dmg`, Windows `.msi`) |

```
backend/   Spring Boot (패키지 com.depositcock)
  app/          설치 앱 실행 (데이터 폴더, 브라우저 열기, 메뉴 막대 아이콘, 127.0.0.1 전용 보안 필터)
  band/         밴드 Open API 클라이언트 (호출 간격 BandCallGate)
  commentorder/ 댓글 가져오기·해석(CommentParser)·집계·주문 반영
  reply/        확인 댓글 초안·보내기
  groupbuy/ order/ deposit/ export/ settings/
frontend/  React (Vite + TS)
scripts/   build-app.sh (설치 파일 만들기)
docs/v2/   v2 설계 문서
```

## 개발 실행 (윤성님 맥북)

```bash
# 백엔드 (http://localhost:17080, 데이터는 backend/data/)
cd backend && ./mvnw spring-boot:run

# 프론트 (다른 터미널, http://localhost:5173 → /api 는 17080 으로 넘김)
cd frontend && npm ci && npm run dev
```

- 테스트: `cd backend && ./mvnw test` / 프론트 타입 검사: `cd frontend && npm run typecheck`
- 테스트는 가짜 밴드 서버(`FakeBandApi`)로 흐름을 확인합니다. Claude 클라우드 서버에서는 `openapi.band.us`가 막혀 있어서 **실제 밴드 API 확인은 맥북에서** 합니다 (설계 10-1 목록).
- 화면 한 번에 확인 (프론트를 jar 안에 넣어 실행):
  ```bash
  cd backend && ./mvnw -Pfrontend -DskipTests package
  java -jar target/depositcock-2.0.0.jar     # http://localhost:17080
  ```

## 설치 파일 만들기

- **맥:** 맥북에서 `./scripts/build-app.sh` → `dist/DepositCock-2.0.0.dmg`
  - 맥북 칩(Apple 칩·인텔)에 맞는 파일이 나옵니다. 판매자 맥이 다른 칩이면 그 칩의 맥에서 만들어야 합니다 [일반 지식, 확인 안 함].
- **Windows·맥(Apple 칩):** GitHub → Actions → **설치 파일** → Run workflow → 끝나면 Artifacts에서 내려받기 (`.github/workflows/release.yml`).
  - Windows `.msi`는 WiX Toolset이 있어야 만들어집니다. GitHub Windows 서버에 WiX가 있는지는 실행해 보기 전에는 모릅니다. 없으면 설치 없이 여는 앱 폴더(zip)를 대신 올립니다.
- 서명하지 않은 파일입니다 (설계 15장 Q5: 나중에 정함). 처음 열 때 경고가 뜹니다 → 아래 "판매자 PC에 설치".

## 판매자 PC에 설치

1. 맥: `.dmg`를 열고 DepositCock을 응용 프로그램 폴더로 끌어 넣습니다. 처음 열 때 "확인되지 않은 개발자" 경고가 뜨면 시스템 설정 → 개인정보 보호 및 보안 → [그래도 열기].
   Windows: `.msi`를 실행합니다. "Windows의 PC 보호" 창이 뜨면 [추가 정보] → [실행].
2. DepositCock을 열면 브라우저에 입금콕 화면(`http://localhost:17080`)이 열립니다. 메뉴 막대(맥)·알림 영역(Windows)의 입금콕 아이콘에서 [입금콕 열기]·[입금콕 끄기]를 고를 수 있습니다.
3. [설정] → 밴드 연결: 판매자 밴드 계정으로 밴드 개발자센터 [내 서비스] → [밴드 계정 연동] → 공구 밴드 선택 → 나온 토큰을 붙여넣고 [연결 확인하고 저장].
4. [공구] → [새 공구 등록]: 밴드 → 공구 글 → 상품·자동 인식 문구 → 등록. 안내 문구를 복사해 밴드 공구 글에 붙입니다.

- 데이터 폴더: 맥 `~/Library/Application Support/DepositCock`, Windows `%APPDATA%\DepositCock` (DB·로그). 밴드 토큰도 여기 DB에 저장되고 저장소에는 올라가지 않습니다.
- 입금콕 화면은 그 PC 안(`127.0.0.1`)에서만 열립니다. 같은 와이파이의 다른 기기에서는 열리지 않습니다.

## 아직 확인하지 못한 것

밴드 API를 실제 토큰으로 불러 보지 못했습니다 (Claude 클라우드 서버에서 막힘). 맥북에서 확인할 목록은 [`docs/v2/design.md` 10-1](docs/v2/design.md)에 있습니다.
예: 댓글 응답에 작성자 `user_key`가 오는지, 댓글 페이지 넘기기 모양, 호출 간격(쿨타임) 길이, 댓글 작성 값을 쿼리로 보내도 되는지.
