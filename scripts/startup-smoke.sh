#!/usr/bin/env bash
set -euo pipefail
pkg=in.advocateoffice.pro.free
mkdir -p smoke-output
capture() {
  adb logcat -d -v threadtime > smoke-output/logcat.txt || true
  adb logcat -b crash -d -v threadtime > smoke-output/crash.txt || true
  adb shell dumpsys activity activities > smoke-output/activities.txt || true
  adb exec-out screencap -p > smoke-output/screen.png || true
  cat smoke-output/crash.txt || true
}
trap capture EXIT
adb shell input keyevent 82
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/.WelcomeActivity"
sleep 8
adb shell pidof "$pkg"
adb shell dumpsys activity activities | grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*in\.advocateoffice\.pro\.free/.*WelcomeActivity'
adb shell uiautomator dump /sdcard/aop-ui.xml
adb pull /sdcard/aop-ui.xml smoke-output/ui.xml
grep -qF 'Open your office' smoke-output/ui.xml
grep -qF 'Google test ads' smoke-output/ui.xml
# Repeat a cold start and check that the native activity stays foregrounded.
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/.WelcomeActivity"
sleep 8
adb shell pidof "$pkg"
adb shell dumpsys activity activities | grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*in\.advocateoffice\.pro\.free/.*WelcomeActivity'
if adb logcat -b crash -d | grep -F "Process: $pkg"; then exit 1; fi
echo "PASS: two cold starts, welcome screen and test-ad label present, no app crash."
