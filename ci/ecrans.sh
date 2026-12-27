#!/usr/bin/env bash
# Rejoue un parcours au format du Galaxy A36, le mercredi 13 janvier 2027 à 8 h 20.
set -x
adb() { timeout ${DELAI:-90} "$(which -a adb | head -1)" "$@"; }
mkdir -p shots
adb root; sleep 3; adb wait-for-device
# Mêmes 384 x 832 dp que le Galaxy A36, en moins de pixels : l'émulateur dessine sans GPU.
adb shell wm size 576x1248; adb shell wm density 240
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell setprop persist.sys.locale fr-FR; adb shell setprop persist.sys.timezone Europe/Paris
adb shell "TZ=UTC date 011307202027.00"; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null
adb install -r $(find apks -name 'app-debug.apk'); adb install -r $(find apks -name '*androidTest*.apk')
# Sans GPU, le lanceur Pixel se bloque et couvre l'app d'un message : il n'est pas testé ici.
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher
# Une image par seconde : les messages restent plus longtemps, par le réglage d'accessibilité que l'app respecte.
adb shell settings put secure accessibility_interactive_ui_timeout_ms 30000
adb shell settings put global hide_error_dialogs 1; adb shell settings put secure anr_show_background 0
adb logcat -c
(timeout 900 "$(which -a adb | head -1)" logcat > shots/direct.txt 2>&1 &)
L=""; for t in $GROUPE; do L="$L,app.nival.TourTest#$t"; done
DELAI=800 adb shell am instrument -w -r -e class "${L#,}" app.nival.test/androidx.test.runner.AndroidJUnitRunner > shots/tests.txt 2>&1
adb pull /sdcard/Android/data/app.nival/files/shots/. shots/ || true
adb pull /sdcard/film.mp4 shots/ || true
if [[ "$GROUPE" == *t03* ]]; then adb shell dumpsys location | head -120 > shots/position.txt; fi
grep -E "app.nival|AndroidRuntime|Choreographer|Davey|lowmemory|ANR|DEBUG  |RuntimeShader|Glance" shots/direct.txt > shots/logcat.txt; rm shots/direct.txt
grep -A40 "FATAL EXCEPTION" shots/logcat.txt > shots/crash.txt || true
# L'APK livré est celui de production : il doit démarrer lui aussi.
if [[ "$GROUPE" == *t01* ]]; then
  adb uninstall app.nival; adb install -r $(find apks -name 'app-release.apk')
  adb logcat -c; adb shell am start -W -n app.nival/.MainActivity > shots/demarrage.txt; sleep 9
  adb exec-out screencap -p > shots/90-release.png
  adb logcat -d | grep -A40 "FATAL EXCEPTION" > shots/crash-release.txt || true
  for i in 1 2 3; do adb shell am force-stop app.nival; adb shell am start -W -n app.nival/.MainActivity >> shots/demarrage.txt; sleep 2; done
  adb shell pidof app.nival || { echo "L'APK de production ne tient pas" ; exit 1; }
fi
grep -q "^OK" shots/tests.txt
