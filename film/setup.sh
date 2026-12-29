set -eu
t=app/src/androidTest
mkdir -p "$t/assets" "$t/java/in/advocateoffice/pro/free"
cp film/Film.java "$t/java/in/advocateoffice/pro/free/"
cp frontend/*.css frontend/*.js frontend/office.html frontend/favicon.svg "$t/assets/"
cp film/demo.js "$t/assets/cloud-office.js"
for f in auth platform subscription-ui native-reminders push-device court-free-sync;do : > "$t/assets/$f.js";done
echo "android.defaultConfig.testInstrumentationRunner = 'in.advocateoffice.pro.free.Film'" >> app/build.gradle
