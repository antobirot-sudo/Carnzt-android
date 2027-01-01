set -e
mkdir -p shots
adb install -r Sobre.apk
for e in accueil explorer limite attente evenements stats; do
  adb shell am force-stop app.sobre
  if [ $e = accueil ]; then adb shell am start -W -n app.sobre/.Main; else adb shell am start -W -n app.sobre/.Main --es apercu $e; fi
  sleep 6
  adb exec-out screencap -p > shots/$e.png
done
adb logcat -d -b crash > shots/crash.txt

# Essai réel du blocage web dans Chrome
adb root >/dev/null; sleep 3
adb shell 'echo "_ --disable-fre --no-first-run --no-default-browser-check" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome
adb shell pm grant com.android.chrome android.permission.POST_NOTIFICATIONS || true
adb shell settings put secure enabled_accessibility_services app.sobre/app.sobre.Guard
adb shell settings put secure accessibility_enabled 1
ouvre() { adb shell am start -W -a android.intent.action.VIEW -d "$1" com.android.chrome >/dev/null; sleep $2; }
ouvre https://example.com 10
n=0
for u in https://m.youtube.com/shorts/abc https://www.instagram.com/explore/; do
  n=$((n+1)); adb logcat -c
  ouvre $u 8
  { echo "== $u"; adb logcat -d -s Sobre; } >> shots/web.txt
  adb exec-out screencap -p > shots/web$n.png
done
