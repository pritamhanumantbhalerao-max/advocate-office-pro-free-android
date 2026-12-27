const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm');
const code=fs.readFileSync('app/src/main/java/in/advocateoffice/pro/free/OfficeActivity.java','utf8');
assert.doesNotMatch(code,/refreshBar|refreshButton|Refresh office"|root\.addView\(guides/);
assert.match(code,/trackRefreshPull\(event\)/);
assert.match(code,/return i\.inset\(in\.left,in\.top,in\.right,in\.bottom\)/);
assert.ok(code.includes('request.hasGesture()&&officePage()'));
assert.ok(code.includes('v6AccountSettings'));
for (const path of ['app/build.gradle','app/src/main/AndroidManifest.xml','app/src/main/java/in/advocateoffice/pro/free/OfficeActivity.java','app/src/main/java/in/advocateoffice/pro/free/WelcomeActivity.java']) {
 assert.doesNotMatch(fs.readFileSync(path,'utf8'),/NativeAds|ca-app-pub-|play-services-ads|user-messaging-platform|gms\.ads|ADS_MODE/);
}
assert.ok(!fs.existsSync('app/src/main/java/in/advocateoffice/pro/free/NativeAds.java'));
assert.match(code,/root\.addView\(web,new LinearLayout\.LayoutParams\(-1,0,1\)\)/);
assert.ok(!code.includes('root.addView(guides'));
console.log('PASS: no ad dependencies or reserved banner row');
