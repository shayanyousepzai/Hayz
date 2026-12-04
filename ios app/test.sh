#!/bin/sh
# Tests the app logic on this Mac, then against a real copy of the backend using its pretend AI.
# Nothing is written inside the repo: the backend is copied to a temporary folder first.
# Needs Xcode and, for the server part, uv (https://docs.astral.sh/uv/).
set -e
cd "$(dirname "$0")"
export DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app/Contents/Developer}"
OUT="${HAYZ_OUT:-${TMPDIR:-/tmp}/hayz-ios}"
mkdir -p "$OUT"

echo "== App logic"
xcrun -sdk macosx swiftc -swift-version 5 Hayz/Core/*.swift Tests/main.swift -o "$OUT/tests"
"$OUT/tests"

UV="${UV:-$(command -v uv || echo "$HOME/.local/bin/uv")}"
if [ ! -x "$UV" ]; then
  echo "== Server tests skipped: uv was not found"
  exit 0
fi

echo "== Against the backend (pretend AI)"
rm -rf "$OUT/backend"
mkdir -p "$OUT/backend"
cp -R ../backend/app ../backend/requirements.txt "$OUT/backend/"
[ -x "$OUT/venv/bin/python" ] || "$UV" venv -q --python 3.12 "$OUT/venv"
"$UV" pip install -q --python "$OUT/venv/bin/python" -r "$OUT/backend/requirements.txt"
PORT="${HAYZ_PORT:-8765}"
SERVER=""
trap '[ -n "$SERVER" ] && kill "$SERVER" 2>/dev/null' EXIT
for BEHAVIOUR in reply action down quota blocked timeout; do
  echo "-- $BEHAVIOUR"
  rm -f "$OUT/test.db"
  (cd "$OUT/backend" && PA_FAKE_BEHAVIOUR="$BEHAVIOUR" PA_DATABASE_PATH="$OUT/test.db" PA_PROVIDER=fake \
    PA_PROVIDER_TIMEOUT_SECONDS=2 PYTHONDONTWRITEBYTECODE=1 \
    exec "$OUT/venv/bin/python" -m uvicorn app.main:app --host 127.0.0.1 --port "$PORT" --no-server-header \
    >"$OUT/server.log" 2>&1) &
  SERVER=$!
  TRIES=0
  until curl -fs "http://127.0.0.1:$PORT/v1/health" >/dev/null 2>&1; do
    TRIES=$((TRIES + 1))
    if [ "$TRIES" -gt 100 ] || ! kill -0 "$SERVER" 2>/dev/null; then
      echo "The server did not start:"; cat "$OUT/server.log"; exit 1
    fi
    sleep 0.2
  done
  CODE=$(cd "$OUT/backend" && PA_DATABASE_PATH="$OUT/test.db" PYTHONDONTWRITEBYTECODE=1 \
    "$OUT/venv/bin/python" -m app.cli pair | grep -oE '[A-Z0-9]{4}-[A-Z0-9]{4}' | head -1)
  HAYZ_SERVER="http://127.0.0.1:$PORT" HAYZ_CODE="$CODE" HAYZ_BEHAVIOUR="$BEHAVIOUR" "$OUT/tests"
  kill "$SERVER"; wait "$SERVER" 2>/dev/null || true
  SERVER=""
done
echo "-- silent server"
"$OUT/venv/bin/python" -c "
import socket, time
s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(('127.0.0.1', $PORT)); s.listen(); held = []
while True: held.append(s.accept())
" &
SERVER=$!
sleep 1
HAYZ_SERVER="http://127.0.0.1:$PORT" HAYZ_BEHAVIOUR=silent "$OUT/tests"
kill "$SERVER"; wait "$SERVER" 2>/dev/null || true
SERVER=""
echo "All tests passed."
