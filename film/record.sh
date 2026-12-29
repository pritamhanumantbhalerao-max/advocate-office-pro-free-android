set -eu
mkdir -p footage
adb shell input keyevent 82
adb shell wm size 720x1280
adb shell wm density 300
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
adb shell screenrecord --bit-rate 5000000 --time-limit 14 /sdcard/intro.mp4 &
r=$!
sleep 1
adb shell am start -W -n in.advocateoffice.pro.free/.WelcomeActivity
wait $r
adb pull /sdcard/intro.mp4 footage/
adb shell am force-stop in.advocateoffice.pro.free
adb shell screenrecord --bit-rate 2300000 --time-limit 98 /sdcard/office.mp4 &
r=$!
sleep 1
adb shell am instrument -w in.advocateoffice.pro.free.test/in.advocateoffice.pro.free.Film &
wait $r
adb pull /sdcard/office.mp4 footage/
adb logcat -d -s OfficeFilm:I AOPOffice:I |tee footage/timing.txt
