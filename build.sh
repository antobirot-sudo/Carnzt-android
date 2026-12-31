set -e
cd "$(dirname "$0")"; rm -rf build; mkdir -p build/classes
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
VER=${VER:-1}
aapt2 compile --dir res -o build/res.zip
aapt2 link -A assets -0 ttf -o build/base.apk -I $SDK --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34 --version-code $VER --version-name 1.0.$VER build/res.zip
javac -nowarn -source 8 -target 8 -bootclasspath $SDK -d build/classes src/app/sobre/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && zip -q base.apk classes.dex)
zipalign -f 4 build/base.apk build/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out Sobre.apk build/aligned.apk
apksigner verify Sobre.apk
