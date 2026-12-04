#!/bin/sh
# Runs the real app on this Mac (Apple's "Mac Catalyst"), walks through its screens against a copy
# of the backend with its pretend AI, and saves pictures to build/screens. A window opens for about
# half a minute. This is a stand-in for the iPhone Simulator, not proof that it works on a phone.
# Run ./test.sh first: it prepares the server.
set -e
cd "$(dirname "$0")"
export DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app/Contents/Developer}"
OUT="${HAYZ_OUT:-${TMPDIR:-/tmp}/hayz-ios}"
[ -x "$OUT/venv/bin/python" ] || { echo "Run ./test.sh first."; exit 1; }
SDK="$(xcrun -sdk macosx --show-sdk-path)"
APP="$OUT/preview/Hayz.app"
SHOTS="$(pwd)/build/screens"
rm -rf "$OUT/preview" "$SHOTS"
mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources" "$SHOTS"

xcrun -sdk macosx swiftc -swift-version 5 -target arm64-apple-ios17.0-macabi -D HAYZ_PREVIEW \
  -Fsystem "$SDK/System/iOSSupport/System/Library/Frameworks" -I "$SDK/System/iOSSupport/usr/lib/swift" \
  -L "$SDK/System/iOSSupport/usr/lib/swift" -parse-as-library -module-name Hayz \
  Hayz/Core/*.swift Hayz/App/*.swift Hayz/Phone/*.swift Preview/*.swift -o "$APP/Contents/MacOS/Hayz"
cp Resources/Fonts/*.ttf Resources/Images/*.png "$APP/Contents/Resources/"
cp Info.plist "$APP/Contents/Info.plist"
plutil -replace CFBundleIdentifier -string com.projectx.pa.ios.preview "$APP/Contents/Info.plist"
plutil -replace CFBundleSupportedPlatforms -json '["MacOSX"]' "$APP/Contents/Info.plist"
plutil -replace LSMinimumSystemVersion -string 14.0 "$APP/Contents/Info.plist"
plutil -remove MinimumOSVersion "$APP/Contents/Info.plist"
plutil -remove LSRequiresIPhoneOS "$APP/Contents/Info.plist"
plutil -replace UIDeviceFamily -json '[2]' "$APP/Contents/Info.plist"
plutil -replace ATSApplicationFontsPath -string . "$APP/Contents/Info.plist"
codesign --force -s - "$APP" 2>/dev/null

PORT="${HAYZ_PORT:-8765}"
rm -f "$OUT/preview.db"
(cd "$OUT/backend" && PA_FAKE_BEHAVIOUR=action PA_DATABASE_PATH="$OUT/preview.db" PA_PROVIDER=fake PYTHONDONTWRITEBYTECODE=1 \
  exec "$OUT/venv/bin/python" -m uvicorn app.main:app --host 127.0.0.1 --port "$PORT" --no-server-header \
  >"$OUT/server.log" 2>&1) &
SERVER=$!
trap 'kill "$SERVER" 2>/dev/null' EXIT
until curl -fs "http://127.0.0.1:$PORT/v1/health" >/dev/null 2>&1; do
  kill -0 "$SERVER" 2>/dev/null || { cat "$OUT/server.log"; exit 1; }
  sleep 0.2
done
CODE=$(cd "$OUT/backend" && PA_DATABASE_PATH="$OUT/preview.db" PYTHONDONTWRITEBYTECODE=1 \
  "$OUT/venv/bin/python" -m app.cli pair | grep -oE '[A-Z0-9]{4}-[A-Z0-9]{4}' | head -1)
HAYZ_SHOTS="$SHOTS" HAYZ_SERVER="http://127.0.0.1:$PORT" HAYZ_CODE="$CODE" "$APP/Contents/MacOS/Hayz" 2>"$OUT/preview.log" &
APP_PID=$!
( sleep 120; kill "$APP_PID" 2>/dev/null ) &
WATCH=$!
STATUS=0
wait "$APP_PID" || STATUS=$?
kill "$WATCH" 2>/dev/null || true
rm -rf "$SHOTS/data"
echo "Pictures are in $SHOTS"
exit "$STATUS"
