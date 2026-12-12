#!/usr/bin/env bash
# src/*.html 을 ../*.png 로 변환합니다 (Microsoft Edge headless 사용).
# 사용법: docs/images/request-flow/src 에서  bash render.sh
set -e
EDGE="/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"
cd "$(dirname "$0")"
SRC_WIN="$(cd . && pwd -W)"
for f in *.html; do
  name="${f%.html}"
  url="file:///$SRC_WIN/$f"
  # 1) 페이지 높이 재기 (HTML 끝의 스크립트가 data-h에 높이를 적어 둠)
  h=$("$EDGE" --headless=new --disable-gpu --window-size=1000,800 --dump-dom "$url" 2>/dev/null | grep -o 'data-h="[0-9]*"' | grep -o '[0-9]*')
  # 2) 그 높이로 2배 해상도 캡처
  "$EDGE" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=2 \
    --window-size=1000,"$h" --screenshot="$SRC_WIN/../$name.png" "$url" 2>/dev/null
  echo "$name.png  (1000 x $h)"
done
