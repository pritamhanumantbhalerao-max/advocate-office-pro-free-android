#!/usr/bin/env bash
set -euo pipefail
pkg=in.advocateoffice.pro.free
url=https://advocate-office-public-free.onrender.com/login.html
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
# Exercise the actual launcher. The first-party browser may have a first-run
# or offline screen on CI; separately verify the forwarded HTTPS URL and that
# the native welcome is not foregrounded. No credentials are entered in CI.
for n in 1 2; do
  adb shell am force-stop "$pkg"
  adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "$pkg/.WelcomeActivity"
  sleep 8
  adb shell dumpsys activity activities > "smoke-output/launch-$n.txt"
  adb logcat -d -s ActivityTaskManager:I > "smoke-output/launch-log-$n.txt"
  grep -F 'com.google.androidbrowserhelper.trusted.LauncherActivity' "smoke-output/launch-log-$n.txt" 
  grep -E 'https://advocate-office-public-free.onrender.com(/login.html|/\.\.\.)?' "smoke-output/launch-log-$n.txt" || grep -F "$url" "smoke-output/launch-$n.txt"
  if grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*in\.advocateoffice\.pro\.free/.*WelcomeActivity' "smoke-output/launch-$n.txt"; then echo 'Old welcome is foregrounded'; exit 1; fi
  adb shell uiautomator dump /sdcard/aop-ui.xml
  adb pull /sdcard/aop-ui.xml "smoke-output/launch-ui-$n.xml"
  if grep -qF 'Open your office' "smoke-output/launch-ui-$n.xml"; then echo 'Old welcome visible'; exit 1; fi
done
# Exercise the component targeted by the launcher shortcut separately.
adb shell am force-stop "$pkg"
adb shell am start -W -a android.intent.action.VIEW -n "$pkg/.WelcomeActivity" --ez showGuide true
sleep 3
adb shell uiautomator dump /sdcard/aop-guide.xml
adb pull /sdcard/aop-guide.xml smoke-output/guide.xml
grep -qF "Daily practice guide" smoke-output/guide.xml
if adb logcat -b crash -d | grep -F "Process: $pkg"; then exit 1; fi
echo "PASS: two direct login route launches, guide activity opens, no app crash."
