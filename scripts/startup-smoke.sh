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
# Verify refresh using the same emulator and test-only APK; cancel first.
ui_dump() {
 adb shell uiautomator dump /sdcard/aop-refresh.xml >/dev/null
 adb pull /sdcard/aop-refresh.xml smoke-output/refresh.xml >/dev/null
}
ui_center() {
 python3 - "$1" <<'PYUI'
import re,sys,xml.etree.ElementTree as ET
target=sys.argv[1].casefold()
for n in ET.parse('smoke-output/refresh.xml').iter('node'):
    if any(n.get(k,'').casefold()==target for k in ('text','content-desc')) and n.get('enabled')=='true':
        a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds','')))
        print((a+c)//2,(b+d)//2);break
else: raise SystemExit(1)
PYUI
}
for n in $(seq 1 10); do
 ui_dump
 if coords=$(ui_center 'Refresh office'); then break; fi
 sleep 2
done
coords=$(ui_center 'Refresh office')
adb shell input tap $coords
sleep 1
ui_dump
grep -q 'Unsaved changes may be lost' smoke-output/refresh.xml
coords=$(ui_center 'Cancel')
adb shell input tap $coords
sleep 1
ui_dump
coords=$(ui_center 'Refresh office')
adb shell input tap $coords
sleep 1
ui_dump
coords=$(ui_center 'Refresh')
adb shell input tap $coords
sleep 3
adb logcat -d -s AOPOffice:I | grep -F 'User-confirmed office refresh'
# Wait for page completion before testing pull gesture.
for n in $(seq 1 10); do
 ui_dump
 if coords=$(ui_center 'Refresh office'); then break; fi
 sleep 2
done
coords=$(python3 - <<'PYPULL'
import re,xml.etree.ElementTree as ET
for n in ET.parse('smoke-output/refresh.xml').iter('node'):
    if n.get('class')=='android.webkit.WebView':
        a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds','')))
        x=(a+c)//2;y=b+20
        print(x,y,x,min(d-20,y+380));break
else: raise SystemExit('WebView bounds missing')
PYPULL
)
adb shell input swipe $coords 450
sleep 1
ui_dump
grep -q 'Unsaved changes may be lost' smoke-output/refresh.xml
coords=$(ui_center 'Cancel')
adb shell input tap $coords
echo 'PASS: refresh confirmation, cancellation, reload and pull gesture.'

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

