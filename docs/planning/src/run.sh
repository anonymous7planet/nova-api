#!/usr/bin/env bash
# 화면기획서 PDF 3개를 다시 만든다. 사용법은 README.md
set -euo pipefail
SRC="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$SRC/../../../.." && pwd)"   # 네 저장소가 나란히 있는 폴더
export OUT="${OUT:-$(mktemp -d)}"   # 앞서 찍은 화면을 다시 쓰려면 같은 폴더를 준다
export ONLY="${*:-app admin web}"   # 바뀐 문서만 만들 수 있다: run.sh app
npm i --prefix "$OUT/tools" --no-audit --no-fund tsx >/dev/null
for p in nova-app-client nova-web-admin nova-web; do [ -d "$ROOT/$p/node_modules" ] || (cd "$ROOT/$p" && npm ci --no-audit --no-fund); done

git -C "$ROOT/nova-app-client" diff --quiet -- src || { echo "nova-app-client 에 저장하지 않은 변경이 있습니다"; exit 1; }
PIDS=()
cleanup() {
  for pid in "${PIDS[@]:-}"; do kill -- "-$pid" 2>/dev/null || true; done
  git -C "$ROOT/nova-app-client" checkout -q -- src/features/signup/components/SignupForm.tsx src/pages/ResetPasswordPage.tsx
}
trap cleanup EXIT
# 가입 단계별 화면을 찍기 위한 임시 수정 (끝나면 되돌린다)
git -C "$ROOT/nova-app-client" apply "$SRC/app-capture.patch"

start() { (cd "$ROOT/$1" && exec setsid "${@:2}" >"$OUT/$1.log" 2>&1) & PIDS+=($!); }
start nova-app-client env BROWSER=none CI=1 npx expo start --web --port 3000 --clear
start nova-web-admin npx vite --port 3001 --strictPort
start nova-web npx vite --port 3002 --strictPort
sleep 30

for w in app:nova-app-client admin:nova-web-admin web:nova-web; do
  [[ " $ONLY " == *" ${w%:*} "* ]] || continue
  (cd "$ROOT/${w#*:}" && "$OUT/tools/node_modules/.bin/tsx" "$SRC/build.mts" "${w%:*}")
done
NODE_PATH="${NODE_PATH:-$(npm root -g)}" node "$SRC/render.cjs"
for w in $ONLY; do cp "$OUT/nova-screen-spec-$w.pdf" "$SRC/.."; done
echo "만들기 끝"
