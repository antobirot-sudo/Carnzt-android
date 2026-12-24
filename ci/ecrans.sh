#!/usr/bin/env bash
# Rejoue un parcours complet au format du Galaxy A36, le mercredi 13 janvier 2027 à 19 h 50.
set -x
# Un émulateur qui plante ne doit pas bloquer la suite.
adb() { timeout ${DELAI:-90} "$(which -a adb | head -1)" "$@"; }
mkdir -p shots
(while sleep 5; do echo "$(date +%T) $(free -m | awk '/Mem/{print "libre " $7}') $(ps -C qemu-system-x86_64-headless,qemu-system-x86_64 -o rss=,pcpu= | tr "\n" " ")"; done > shots/hote.txt 2>&1 &)
adb root; sleep 3; adb wait-for-device
# Mêmes 384 x 832 dp que le Galaxy A36, en moins de pixels : l'émulateur dessine sans GPU.
adb shell wm size 720x1560; adb shell wm density 300
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell "TZ=UTC date 011319502027.00"; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null
adb shell settings put system haptic_feedback_enabled 1
adb push app/src/main/res/drawable-nodpi/ph_cafe.webp app/src/main/res/drawable-nodpi/ph_bike.webp /sdcard/Pictures/
adb shell content call --method scan_volume --uri content://media --arg external_primary >/dev/null
adb install -r $(find apks -name 'app-debug.apk'); adb install -r $(find apks -name '*androidTest*.apk')
adb shell settings put global hide_error_dialogs 1; adb shell settings put secure anr_show_background 0
adb logcat -c
(timeout 700 "$(which -a adb | head -1)" logcat > shots/direct.txt 2>&1 &)
L=""; for t in $GROUPE; do L="$L,app.lockin.TourTest#$t"; done
DELAI=660 adb shell am instrument -w -r -e class "${L#,}" app.lockin.test/androidx.test.runner.AndroidJUnitRunner > shots/tests.txt 2>&1
sudo dmesg | tail -25 > shots/noyau.txt; ps aux | grep -i qemu | cut -c1-200 >> shots/noyau.txt
adb pull /sdcard/Android/data/app.lockin/files/shots/. shots/ || true
adb pull /sdcard/Android/data/app.lockin/files/film.mp4 shots/ || true
adb pull /sdcard/Android/data/app.lockin/files/lancement.mp4 shots/ || true
grep -E "app.lockin|AndroidRuntime|Choreographer|Davey|lowmemory|ANR|DEBUG  " shots/direct.txt > shots/logcat.txt; tail -300 shots/direct.txt > shots/fin-journal.txt; rm shots/direct.txt
grep -A30 "FATAL EXCEPTION" shots/logcat.txt > shots/crash.txt || true
adb shell dumpsys gfxinfo app.lockin | head -40 > shots/gfx.txt
# Android coupe souvent les apps en arrière-plan : le widget doit répondre quand Lock-in n'est plus en mémoire.
if [[ "$GROUPE" == *widget* ]]; then
  toucher() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; python3 - "$1" <<'PY'
import re,sys
for n in re.findall(r'<node [^>]*>',open('u.xml',encoding='utf8').read()):
    if 'content-desc="'+sys.argv[1] in n:
        a=[int(x) for x in re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1))]; print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
  }
  # La fin des tests force l'arrêt de l'app : on la rouvre, on revient à l'accueil, puis Android la coupe.
  adb shell am start -W -n app.lockin/.MainActivity >/dev/null; sleep 8; adb shell input keyevent HOME; sleep 4
  adb shell input swipe 640 700 80 700 150; sleep 3; adb shell am kill app.lockin; sleep 2
  echo "avant : [$(adb shell pidof app.lockin)]" > shots/widget-coupe.txt
  adb exec-out screencap -p > shots/99-widget-avant-coupure.png
  P=$(toucher "Lancer"); echo "zone : $P" >> shots/widget-coupe.txt; adb shell input tap $P; sleep 6
  echo "après : [$(adb shell pidof app.lockin)]" >> shots/widget-coupe.txt
  adb exec-out screencap -p > shots/99-widget-app-coupee.png
fi
# L'APK livré est celui de production : il doit démarrer lui aussi.
adb uninstall app.lockin; adb install -r $(find apks -name 'app-release.apk')
adb logcat -c; adb shell am start -W -n app.lockin/.MainActivity > shots/demarrage.txt; sleep 6
adb exec-out screencap -p > shots/90-release.png
adb logcat -d | grep -A30 "FATAL EXCEPTION" > shots/crash-release.txt || true
adb shell am force-stop app.lockin; for i in 1 2 3; do adb shell am start -W -n app.lockin/.MainActivity >> shots/demarrage.txt; sleep 2; adb shell am force-stop app.lockin; done
grep -q "^OK" shots/tests.txt
