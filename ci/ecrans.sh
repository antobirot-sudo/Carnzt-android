#!/usr/bin/env bash
# Rejoue un parcours complet sur un écran 1080 x 2340 (Galaxy A36), le mercredi 13 janvier 2027 à 19 h 50.
set -x
mkdir -p shots
adb root; sleep 3; adb wait-for-device
adb shell wm size 1080x2340; adb shell wm density 450
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell setprop persist.sys.timezone Europe/Madrid; adb shell cmd alarm set-timezone Europe/Madrid
adb shell "TZ=UTC date 011318502027.00"; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null
adb shell settings put system haptic_feedback_enabled 1
adb push app/src/main/res/drawable-nodpi/ph_cafe.webp app/src/main/res/drawable-nodpi/ph_bike.webp /sdcard/Pictures/
adb shell content call --method scan_volume --uri content://media --arg external_primary >/dev/null
adb install -r $(find apks -name 'app-debug.apk'); adb install -r $(find apks -name '*androidTest*.apk')
adb logcat -c
adb shell am instrument -w -r app.lockin.test/androidx.test.runner.AndroidJUnitRunner > shots/tests.txt 2>&1
adb pull /sdcard/Android/data/app.lockin/files/shots/. shots/ || true
adb pull /sdcard/Android/data/app.lockin/files/film.mp4 shots/ || true
adb logcat -d > shots/logcat.txt
grep -A30 "FATAL EXCEPTION" shots/logcat.txt > shots/crash.txt || true
adb shell dumpsys gfxinfo app.lockin | head -40 > shots/gfx.txt
# L'APK livré est celui de production : il doit démarrer lui aussi.
adb uninstall app.lockin; adb install -r $(find apks -name 'app-release.apk')
adb logcat -c; adb shell am start -W -n app.lockin/.MainActivity > shots/demarrage.txt; sleep 6
adb exec-out screencap -p > shots/90-release.png
adb logcat -d | grep -A30 "FATAL EXCEPTION" > shots/crash-release.txt || true
adb shell am force-stop app.lockin; for i in 1 2 3; do adb shell am start -W -n app.lockin/.MainActivity >> shots/demarrage.txt; sleep 2; adb shell am force-stop app.lockin; done
grep -q "^OK" shots/tests.txt
