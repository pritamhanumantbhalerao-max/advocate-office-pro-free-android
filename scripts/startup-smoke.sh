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
grep -qF 'Practice guide' smoke-output/ui.xml
if grep -qF 'Google test ads' smoke-output/ui.xml; then echo 'Unexpected ad on welcome screen'; exit 1; fi
# Repeat a cold start and check that the native activity stays foregrounded.
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/.WelcomeActivity"
sleep 8
adb shell pidof "$pkg"
adb shell dumpsys activity activities | grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*in\.advocateoffice\.pro\.free/.*WelcomeActivity'
if adb logcat -b crash -d | grep -F "Process: $pkg"; then exit 1; fi
# Exercise the actual guide button. adb am start on the same foreground Activity
# can deliver onNewIntent without calling onCreate, which is not a button test.
adb shell uiautomator dump /sdcard/aop-welcome-fresh.xml
adb pull /sdcard/aop-welcome-fresh.xml smoke-output/welcome-fresh.xml
read -r gx gy <<< "$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for node in ET.parse('smoke-output/welcome-fresh.xml').iter('node'):
    if 'Practice guide' in node.get('text','') and node.get('clickable')=='true':
        nums=list(map(int,re.findall(r'\d+',node.attrib['bounds'])))
        print((nums[0]+nums[2])//2,(nums[1]+nums[3])//2)
        break
else:
    raise SystemExit('Practice guide button not found')
PY
)"
adb shell input tap "$gx" "$gy"
sleep 3
adb shell uiautomator dump /sdcard/aop-guide.xml
adb pull /sdcard/aop-guide.xml smoke-output/guide.xml
grep -qF "Daily practice guide" smoke-output/guide.xml
if adb logcat -b crash -d | grep -F "Process: $pkg"; then exit 1; fi
echo "PASS: two cold starts, ad-free welcome, educational guide opens, no app crash."
