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
# Exercise the offline screen before any first launch on this disposable emulator.
restore_network() {
 adb shell cmd connectivity airplane-mode disable
 adb shell svc wifi enable
 adb shell svc data enable
}
trap 'restore_network; capture' EXIT
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
sleep 3
adb shell am start -W -n "$pkg/.WelcomeActivity"
sleep 9
ui_dump
cp smoke-output/refresh.xml smoke-output/offline.xml
adb exec-out screencap -p > smoke-output/offline.png
if grep -qiE 'onrender\.com|https?://|ERR_FAILED|net::|Web page not available|android.webkit.WebView' smoke-output/offline.xml; then
 echo 'Unexpected browser error or URL exposed';exit 1
fi
grep -q 'Unable to open your office' smoke-output/offline.xml
coords=$(ui_center 'Retry / पुन्हा प्रयत्न करा')
restore_network
trap capture EXIT
sleep 8
adb shell input tap $coords
for n in $(seq 1 10); do
 sleep 2
 ui_dump
 if grep -qi 'username' smoke-output/refresh.xml; then break; fi
 if grep -q 'Retry /' smoke-output/refresh.xml; then adb shell input tap $coords; fi
done
grep -qi 'username' smoke-output/refresh.xml
cp smoke-output/refresh.xml smoke-output/recovered.xml
echo 'PASS: offline screen hides browser and URL, Retry restores sign in.'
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
adb logcat -d -s AOPOffice:I | grep -F 'Courthouse intro drawn'
echo 'PASS: native courthouse and title rendered on startup.'
# Verify refresh using the same emulator and test-only APK; cancel first.
pull_refresh() {
 ui_dump
 if grep -q 'content-desc="Refresh office"' smoke-output/refresh.xml; then exit 1; fi
coords=$(python3 - <<'PYPULL'
import re,xml.etree.ElementTree as ET
for n in ET.parse('smoke-output/refresh.xml').iter('node'):
    if n.get('class')=='android.webkit.WebView':
        a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds','')))
        # Start inside the header, clear of Android's status-bar pull zone.
        x=(a+c)//2;y=b+145
        print(x,y,x,min(d-20,y+540));break
else: raise SystemExit('WebView bounds missing')
PYPULL
)
adb shell input swipe $coords 550
sleep 2
ui_dump
grep -q 'Unsaved changes may be lost' smoke-output/refresh.xml
}
for n in $(seq 1 10); do
 ui_dump
 if grep -qi 'username' smoke-output/refresh.xml; then break; fi
 sleep 2
done
pull_refresh
coords=$(ui_center 'Cancel')
adb shell input tap $coords
sleep 1
pull_refresh
coords=$(ui_center 'Refresh')
adb shell input tap $coords
sleep 3
adb logcat -d -s AOPOffice:I | grep -F 'User-confirmed office refresh'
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

