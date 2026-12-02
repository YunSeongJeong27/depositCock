#!/usr/bin/env bash
# 입금콕 설치 파일 만들기 (docs/v2/design.md 13-3·13-5-9).
# JDK 의 jpackage 로 "자바 + 입금콕"을 한 덩어리 설치 파일로 묶는다. 다른 운영체제용 파일은 만들 수 없어서
# 맥 설치 파일(.dmg)은 맥에서, Windows 설치 파일(.msi)은 Windows 에서 만든다 (GitHub Actions: .github/workflows/release.yml).
#
# 쓰는 법 (윤성님 맥북, 저장소 맨 위 폴더에서):
#   ./scripts/build-app.sh            → dist/ 에 DepositCock-<버전>.dmg
#   ./scripts/build-app.sh app-image  → dist/ 에 설치 없이 여는 앱 폴더 (빠른 확인용)
# 필요: JDK 21 (jpackage 포함), Node.js 22 (화면 빌드). 서명은 하지 않는다 (2026-12-02 Q5: 나중에 정함)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TYPE="${1:-}"
# 입금콕 버전: pom.xml 의 <artifactId>depositcock</artifactId> 바로 다음 <version>
VERSION="$(awk '/<artifactId>depositcock<\/artifactId>/{found=1; next} found && /<version>/{gsub(/.*<version>|<\/version>.*/, ""); print; exit}' "$ROOT/backend/pom.xml")"
NAME="DepositCock"
OS="$(uname -s)"

if [ -z "$TYPE" ]; then
  case "$OS" in
    Darwin) TYPE="dmg" ;;
    MINGW*|MSYS*|CYGWIN*) TYPE="msi" ;;
    *) TYPE="app-image" ;;
  esac
fi

echo "▶ 입금콕 $VERSION 빌드 ($OS, $TYPE)"
cd "$ROOT/backend"
./mvnw -q -B -Pfrontend -DskipTests package

INPUT="$ROOT/backend/target/jpackage-input"
rm -rf "$INPUT" "$ROOT/dist"
mkdir -p "$INPUT" "$ROOT/dist"
cp "$ROOT/backend/target/depositcock-$VERSION.jar" "$INPUT/"

# 자바 실행 환경에 넣을 모듈: java.se 전체 + 밴드 HTTPS 연결(jdk.crypto.ec), Hibernate·Jackson 이 쓰는 jdk.unsupported 등
MODULES="java.se,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.localedata,jdk.charsets,jdk.management,jdk.net,jdk.naming.dns"

ARGS=(
  --type "$TYPE"
  --name "$NAME"
  --app-version "$VERSION"
  --vendor "DepositCock"
  --description "입금콕 - 밴드 댓글 주문 비서"
  --input "$INPUT"
  --main-jar "depositcock-$VERSION.jar"
  --dest "$ROOT/dist"
  --add-modules "$MODULES"
  --java-options "-Ddepositcock.desktop=true"
  --java-options "-Dfile.encoding=UTF-8"
  --java-options "-Xmx512m"
)

case "$OS" in
  Darwin)
    # 독(Dock)에 자바 아이콘을 띄우지 않고 메뉴 막대 아이콘으로만 [열기]·[끄기]를 둔다
    ARGS+=(--java-options "-Dapple.awt.UIElement=true" --mac-package-identifier "kr.depositcock.app")
    ;;
  MINGW*|MSYS*|CYGWIN*)
    # 관리자 권한 없이 사용자 폴더에 설치, 시작 메뉴·바탕화면 바로가기. 업그레이드 때 같은 앱으로 알아보는 고정 UUID
    if [ "$TYPE" != "app-image" ]; then
      ARGS+=(--win-menu --win-shortcut --win-per-user-install --win-dir-chooser
             --win-upgrade-uuid "6d4f3c1e-2b7a-4f5e-9c8d-0a1b2c3d4e5f")
    fi
    ;;
esac

jpackage "${ARGS[@]}"
echo "✔ 만든 파일:"
ls -la "$ROOT/dist"
