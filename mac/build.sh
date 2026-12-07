#!/bin/bash
# Compile Carnet.app pour Mac Intel (x86_64) et Apple Silicon, sans projet Xcode.
set -euo pipefail
cd "$(dirname "$0")"
SDK=$(xcrun --sdk macosx --show-sdk-path)
rm -rf build && mkdir -p build
for arch in x86_64 arm64; do
  xcrun swiftc -O -parse-as-library -sdk "$SDK" -target ${arch}-apple-macos13.0 Sources/*.swift -o build/Carnet-$arch
done
APP=build/Carnet.app
mkdir -p $APP/Contents/MacOS $APP/Contents/Resources
lipo -create build/Carnet-x86_64 build/Carnet-arm64 -output $APP/Contents/MacOS/Carnet
sed "s/BUILD/${BUILD_NUMBER:-1}/" Info.plist > $APP/Contents/Info.plist
cp Resources/*.ttf $APP/Contents/Resources/ 2>/dev/null || true
if [ -f Resources/icon.png ]; then
  mkdir -p build/AppIcon.iconset
  for z in 16 32 128 256 512; do
    sips -z $z $z Resources/icon.png --out build/AppIcon.iconset/icon_${z}x${z}.png >/dev/null
    sips -z $((z*2)) $((z*2)) Resources/icon.png --out build/AppIcon.iconset/icon_${z}x${z}@2x.png >/dev/null
  done
  iconutil -c icns build/AppIcon.iconset -o $APP/Contents/Resources/AppIcon.icns
fi
codesign --force --deep -s - $APP
cd build && ditto -c -k --keepParent Carnet.app ../../Carnet-Mac.zip
echo "OK : Carnet-Mac.zip"
