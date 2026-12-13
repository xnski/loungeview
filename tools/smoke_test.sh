#!/usr/bin/env bash
# Installs the APK on the connected device/emulator and walks every settings page with remote keys.
# usage: tools/smoke_test.sh <apk>
set -euo pipefail
PKG=io.github.xnski.loungeview; CLS=io.github.jqssun.airplay; OUT=smoke; mkdir -p "$OUT"
keys() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.5; done; }
shot() { sleep 1; adb exec-out screencap -p > "$OUT/$1.png"; }
setting() { adb shell am broadcast -n $PKG/$CLS.SettingsReceiver -a $CLS.SET_SETTING --es key "$1" --es value "$2" | grep -q "$1=$2"; }

adb install -g "$1"
adb shell settings put system accelerometer_rotation 0
adb logcat -c
adb shell am start -W -n $PKG/$CLS.MainActivity
sleep 15; shot home
setting dlna true; sleep 6
keys DPAD_CENTER; sleep 1; shot general
keys DPAD_DOWN; shot picture
keys DPAD_DOWN; shot sound
keys DPAD_DOWN; shot advanced
keys DPAD_RIGHT DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; shot advanced_rows
keys BACK; shot back_home

adb logcat -d > "$OUT/logcat.txt"
fail=0
check() { if "${@:2}"; then echo "ok   $1"; else echo "FAIL $1"; fail=1; fi; }
check "process is alive" bash -c "adb shell pidof $PKG | grep -q ."
check "no crash" bash -c "! grep -E 'FATAL EXCEPTION|UnsatisfiedLinkError' $OUT/logcat.txt"
check "airplay server started" grep -q "Server started on port" "$OUT/logcat.txt"
check "dlna renderer started" grep -q "DLNA ready at" "$OUT/logcat.txt"
exit $fail
