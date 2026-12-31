set -e
mkdir -p shots
adb install -r Sobre.apk
for e in accueil explorer limite attente; do
  adb shell am force-stop app.sobre
  if [ $e = accueil ]; then adb shell am start -W -n app.sobre/.Main; else adb shell am start -W -n app.sobre/.Main --es apercu $e; fi
  sleep 6
  adb exec-out screencap -p > shots/$e.png
done
adb logcat -d -b crash > shots/crash.txt
