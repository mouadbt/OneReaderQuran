#!/usr/bin/env bash
# Takes app screenshots on a running emulator: bash tools/screenshots.sh <debug.apk> <out-dir>
set -euo pipefail
APK="$1"
OUT="$2"
PKG=io.github.mouadbt.onereaderquran.debug
ACT=io.github.mouadbt.onereaderquran.MainActivity
mkdir -p "$OUT"
rm -f "$OUT"/*.png

adb install -r "$APK"

# No "app isn't responding" dialogs from the emulator's own apps in the pictures.
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_HOME
sleep 20

# Clean status bar: fixed clock, full battery, no notifications.
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 1200
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4 -e mobile hide
demo notifications -e visible false

# Waits until the app shows text (not just its window background), up to 60 s, and prints how
# long that took, so a slow start shows up in the log instead of as a blank picture.
wait_ready() {
  local t0 now
  t0=$(date +%s)
  while :; do
    if adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 &&
      adb shell cat /sdcard/ui.xml | grep -o '<node [^>]*>' | grep 'onereaderquran' | grep -q 'text="[^"]'; then
      echo "$1: ready after $(( $(date +%s) - t0 )) s"
      return 0
    fi
    now=$(date +%s)
    if [ $(( now - t0 )) -ge 60 ]; then echo "warning: $1 not ready after 60 s"; return 0; fi
    sleep 1
  done
}

shot() {
  wait_ready "$1"
  sleep "${2:-3}"
  adb shell pidof "$PKG" >/dev/null || echo "warning: app not running before $1"
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true
  adb exec-out screencap -p > "$OUT/$1.png"
  echo "saved $1.png"
}
launch() {
  adb shell am force-stop "$PKG"
  if [ -n "${1:-}" ]; then
    adb shell am start -W -n "$PKG/$ACT" --es open "$1" >/dev/null
  else
    adb shell am start -W -n "$PKG/$ACT" >/dev/null
  fi
}

adb shell cmd uimode night no
launch;        shot 1_home
launch 1:1;    shot 2_al_fatiha
launch 2:1;    shot 3_al_baqarah
launch 2:255;  shot 4_ayat_al_kursi
launch 7:206;  shot 5_sajdah
launch 112:1;  shot 6_al_ikhlas
adb shell cmd uimode night yes
sleep 15 # let the launcher and system UI finish switching to dark first
launch 36:1;   shot 7_ya_sin_dark
launch;        shot 8_home_dark
adb shell cmd uimode night no
demo exit

echo "---- app log ----"
adb logcat -d -v time | grep -iE "OneReaderQuran|onereaderquran|AndroidRuntime|FATAL|ANR in" | tail -120 || true
