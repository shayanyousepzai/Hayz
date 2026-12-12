#!/bin/sh
# Builds Hayz for iPhone without opening Xcode:
#   build/Hayz.ipa        the install file for a real iPhone (not signed yet; Impactor signs it)
# and checks that the same code also compiles for the iPhone Simulator.
# Needs Xcode. It does not need Xcode's large "iOS" download.
set -e
cd "$(dirname "$0")"
export DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app/Contents/Developer}"
SOURCES="Hayz/Core/*.swift Hayz/App/*.swift Hayz/Phone/*.swift"
rm -rf build
APP=build/Payload/Hayz.app
mkdir -p "$APP" build/check

echo "== Checking the Simulator build compiles"
xcrun -sdk iphonesimulator swiftc -swift-version 5 -target arm64-apple-ios17.0-simulator \
  -parse-as-library -module-name Hayz $SOURCES -o build/check/Hayz

echo "== Building for iPhone"
xcrun -sdk iphoneos swiftc -O -swift-version 5 -target arm64-apple-ios17.0 \
  -parse-as-library -module-name Hayz $SOURCES -o "$APP/Hayz"

cp Resources/Fonts/*.ttf Resources/Images/*.png "$APP/"
mkdir -p "$APP/Licences"
cp Resources/Licences/*.txt "$APP/Licences/"
sips -z 120 120 Resources/Icon/icon.png --out "$APP/AppIcon60x60@2x.png" >/dev/null
sips -z 180 180 Resources/Icon/icon.png --out "$APP/AppIcon60x60@3x.png" >/dev/null
# Google and email sign-in need the iPhone settings file from Firebase. Without it Hayz offers the
# pairing code instead. It holds no secret, but it is the owner's to download (README.md).
if [ -f Resources/GoogleService-Info.plist ]; then
  cp Resources/GoogleService-Info.plist "$APP/"
fi
cp Info.plist "$APP/Info.plist"
plutil -lint "$APP/Info.plist" >/dev/null
plutil -convert binary1 "$APP/Info.plist"
rm -rf build/check

(cd build && zip -qr Hayz.ipa Payload)
echo "Built $(pwd)/build/Hayz.ipa"
