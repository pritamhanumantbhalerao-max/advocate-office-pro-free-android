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
for n in 1 2; do
 adb shell am force-stop "$pkg"
 adb shell am start -W -n "$pkg/.WelcomeActivity"
 sleep 5
 adb shell dumpsys activity activities | grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*in\.advocateoffice\.pro\.free/.*OfficeActivity'
 adb logcat -d -s AOPOffice:I | grep -F 'Direct office login route: https://advocate-office-public-free.onrender.com/login.html'
 adb shell uiautomator dump /sdcard/aop-ui.xml
 adb pull /sdcard/aop-ui.xml "smoke-output/login-$n.xml"
 if grep -qE 'Open your office|Google test advertisement|Advertising privacy choices' "smoke-output/login-$n.xml"; then exit 1; fi
done
adb shell am force-stop "$pkg"
adb shell am start -W -a android.intent.action.VIEW -n "$pkg/.WelcomeActivity" --ez showGuide true
sleep 3
adb shell uiautomator dump /sdcard/aop-guide.xml
adb pull /sdcard/aop-guide.xml smoke-output/guide.xml
grep -qF 'Daily practice guide' smoke-output/guide.xml
grep -qF 'Review the court diary' smoke-output/guide.xml
coords=$(python3 - <<'PYXML'
import re, xml.etree.ElementTree as ET
for n in ET.parse('smoke-output/guide.xml').iter('node'):
    if n.get('text')=='Next guide':
        a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds','')))
        print((a+c)//2,(b+d)//2)
        break
else: raise SystemExit('Next guide button missing')
PYXML
)
adb shell input tap $coords
sleep 2
adb shell uiautomator dump /sdcard/aop-guide2.xml
adb pull /sdcard/aop-guide2.xml smoke-output/guide2.xml
grep -qF 'Track fees clearly' smoke-output/guide2.xml
if adb logcat -b crash -d | grep -F "Process: $pkg"; then exit 1; fi
echo "PASS: direct first-party login activity twice, guide chapter transition, no login ads, no crash."

