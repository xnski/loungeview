#!/usr/bin/env bash
# Installs the APK on the connected device/emulator and walks every settings page with remote keys.
# usage: tools/smoke_test.sh <apk>
set -euo pipefail
PKG=io.github.xnski.loungeview; CLS=io.github.jqssun.airplay; OUT=smoke; mkdir -p "$OUT"
keys() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.5; done; }
shot() { sleep 1; adb exec-out screencap -p > "$OUT/$1.png"; }
setting() { adb shell am broadcast -n $PKG/$CLS.SettingsReceiver -a $CLS.SET_SETTING --es key "$1" --es value "$2" | grep -q "$1=$2"; }
# the page must really be on screen: look for a row that only exists there (English interface)
fail=0
check() { if "${@:2}"; then echo "ok   $1"; else echo "FAIL $1"; fail=1; fi; }
see() {
  for _ in 1 2 3; do
    adb shell uiautomator dump /sdcard/smoke.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/smoke.xml 2>/dev/null | grep -qF "text=\"$1\"" && return 0
    sleep 1
  done
  return 1
}
# only this app's crashes count: the log also holds errors from the system and other apps
crashed() { grep -E "Process: $PKG(,|\$)|>>> $PKG <<<|^[^ ]+ +[^ ]+ +$1 .*UnsatisfiedLinkError" "$2"; }

adb install -r -g "$1"
adb logcat -c
adb shell am start -W -n $PKG/$CLS.MainActivity
sleep 15; PID=$(adb shell pidof $PKG | tr -d '\r') || true; shot home; check "home" see "Ready to receive"
setting dlna true; sleep 6
keys DPAD_CENTER; shot general; check "general page" see "Receiving"
keys DPAD_DOWN; shot picture; check "picture page" see "Resolution"
keys DPAD_DOWN; shot sound; check "sound page" see "Buffer preference"
keys DPAD_DOWN; shot advanced; check "advanced page" see "DLNA"
keys DPAD_RIGHT DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; shot advanced_rows
keys BACK; shot back_home; check "back to home" see "Ready to receive"

adb logcat -d > "$OUT/logcat.txt"
check "process never restarted" test -n "$PID" -a "$PID" = "$(adb shell pidof $PKG | tr -d '\r')"
check "no crash" eval '! crashed "$PID" "$OUT/logcat.txt"'
check "airplay server started" grep -q "Server started on port" "$OUT/logcat.txt"
check "dlna renderer started" grep -q "DLNA ready at" "$OUT/logcat.txt"
exit $fail
