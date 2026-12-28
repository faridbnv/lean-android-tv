#!/usr/bin/env bash
# Does Home start and take keys on this Android version? Run by CI on Android TV emulators, against the connected adb
# device. NOT for a real TV: it makes itself Home and presses keys.
set -euo pipefail
APK="${1:?usage: emulator-smoke.sh <apk>}"
[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ] || [ "$(adb shell getprop ro.boot.qemu | tr -d '\r')" = 1 ] \
  || { echo "this is not an emulator" >&2; exit 2; }
PKG=com.gathin.tvhome
fail() { echo "FAILED: $1" >&2; adb logcat -b crash -d | tail -60 >&2; exit 1; }
echo "Android $(adb shell getprop ro.build.version.release | tr -d '\r'), SDK $(adb shell getprop ro.build.version.sdk | tr -d '\r')"
adb logcat -b crash -c || true
adb install -r "$APK"
adb shell pm grant $PKG android.permission.READ_TV_LISTINGS || true
adb shell settings put secure enabled_accessibility_services $PKG/.HomeKeyService
adb shell settings put secure accessibility_enabled 1
adb shell am start -W -n $PKG/.MainActivity | tee /tmp/start.txt
grep -q 'Status: ok' /tmp/start.txt || fail "Home did not start"
sleep 8
front() { adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -n 1; }
front | grep -q "$PKG/.MainActivity" || fail "Home is not in front: $(front)"
# Asked of the activity manager: accessibility's own dump names a service only by its label on Android 8 and 9.
adb shell dumpsys activity services $PKG > /tmp/services.txt
grep -q 'ServiceRecord.*HomeKeyService' /tmp/services.txt || { cat /tmp/services.txt >&2; fail "the button helper is not running"; }
# Along the dock, down, back up, the panel and out of it, a tile's menu and out of it.
for key in DPAD_RIGHT DPAD_LEFT DPAD_DOWN DPAD_UP DPAD_UP BACK SETTINGS BACK MENU BACK; do
  adb shell input keyevent "KEYCODE_$key"; sleep 1
done
# Leave for another app and come back, twice.
for _ in 1 2; do
  adb shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 3
  adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
done
front | grep -q "$PKG/.MainActivity" || fail "Home did not come back: $(front)"
adb shell pidof $PKG >/dev/null || fail "Home is not running"
if adb logcat -b crash -d | grep -q "Process: $PKG"; then fail "Home crashed"; fi
echo "Home starts, takes keys and comes back."
