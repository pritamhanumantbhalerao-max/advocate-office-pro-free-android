package in.advocateoffice.pro.free;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.webkit.WebView;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A consented, read-only Android Storage Access Framework document link.
 * No broad storage permission, accessibility service, account credentials,
 * background scraping or access to the private storage of another app.
 */
final class CourtExportLink {
    static final int PICK_DOCUMENT=4412;
    private static final int MAX_BYTES=5_000_000, CHUNK=60_000;
    private final Activity activity;
    private final WebView web;
    private final BooleanSupplier ready;
    private final SharedPreferences prefs;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean busy, closed;
    private int generation;
    private String pickerOwner;

    CourtExportLink(Activity activity,WebView web,BooleanSupplier ready) {
        this.activity=activity; this.web=web; this.ready=ready;
        prefs=activity.getSharedPreferences("court_export_link",Activity.MODE_PRIVATE);
    }
    private boolean available(){return !closed&&!activity.isFinishing()&&!activity.isDestroyed()&&ready.getAsBoolean();}
    static boolean isCommand(Uri uri){return "advpro".equalsIgnoreCase(uri.getScheme())&&"court-import".equalsIgnoreCase(uri.getHost())&&uri.getPort()==-1&&uri.getQuery()==null&&uri.getFragment()==null;}
    private static String q(String s){return JSONObject.quote(s==null?"":s);}
    private static String decodeString(String result){
        try {Object value=new JSONTokener(result==null?"null":result).nextValue();return value instanceof String?(String)value:null;}catch(Exception e){return null;}
    }
    private String uriFor(String owner){return owner.equals(prefs.getString("owner",""))?prefs.getString("uri",""):"";}
    private void context(Consumer<String> done){
        if(!available()){done.accept(null);return;}
        final int g=generation;
        web.evaluateJavascript("(function(){try{return typeof window.aopCourtImportContext==='function'?window.aopCourtImportContext():null}catch(e){return null}})()",raw->{
            if(g!=generation||!available()){done.accept(null);return;}
            String owner=decodeString(raw);
            done.accept(owner!=null&&owner.matches("[A-Za-z0-9-]{16,80}")?owner:null);
        });
    }
    private void status(String owner,boolean linked,String message){
        if(!available())return;
        web.evaluateJavascript("(function(){try{return window.aopCourtImportNativeStatus("+q(owner)+","+linked+","+q(message)+")}catch(e){return false}})()",null);
    }
    void resume(){check(0,generation);}
    private void check(int attempt,int g){
        if(closed||generation!=g||!available())return;
        context(owner->{
            if(g!=generation||closed)return;
            if(owner==null){if(attempt<50&&available())handler.postDelayed(()->check(attempt+1,g),600);return;}
            if(pickerOwner!=null||busy)return;
            String uri=uriFor(owner);
            if(uri.isEmpty()){status(owner,false,"Not connected. Export My Cases in eCourts, then connect the file.");return;}
            read(owner,false);
        });
    }
    void invalidate(){generation++;busy=false;handler.removeCallbacksAndMessages(null);}
    void destroy(){closed=true;invalidate();io.shutdownNow();}
    boolean command(Uri uri,boolean gesture){
        if(!isCommand(uri))return false;
        // Do not let an external page or an unsolicited script initiate a picker.
        if(!gesture||!available())return true;
        final String path=uri.getPath();
        context(owner->{
            if(owner==null)return;
            if("/connect".equals(path)){
                if(busy||pickerOwner!=null)return;
                new AlertDialog.Builder(activity).setTitle("Connect eCourts export")
                    .setMessage("Select the official eCourts My Cases TXT/JSON export. This grants read-only access to that single file. When you open AdvPro in this account, newly exported cases will be added to your cloud office; existing cases and notes stay unchanged. Re-export in eCourts to update the file. No access to eCourts private storage. You can disconnect anytime. Connecting a different file replaces the current link on this device.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Choose file",(d,w)->pick(owner)).show();
            }else if("/sync".equals(path)){
                if(uriFor(owner).isEmpty())status(owner,false,"Connect an export file first.");
                else read(owner,true);
            }else if("/disconnect".equals(path))disconnect(owner);
        });
        return true;
    }
    private void pick(String owner){
        if(!available()||pickerOwner!=null)return;
        pickerOwner=owner;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/plain","application/json","application/octet-stream"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{activity.startActivityForResult(intent,PICK_DOCUMENT);}catch(RuntimeException e){pickerOwner=null;status(owner,false,"File picker unavailable.");}
    }
    void result(int result,Intent data){
        final String owner=pickerOwner;
        if(owner==null||result!=Activity.RESULT_OK||data==null||data.getData()==null){pickerOwner=null;return;}
        final Uri uri=data.getData();
        if(!"content".equalsIgnoreCase(uri.getScheme())){pickerOwner=null;status(owner,false,"Choose a file from the Android document picker.");return;}
        try{
            activity.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }catch(RuntimeException e){pickerOwner=null;status(owner,!uriFor(owner).isEmpty(),"This file provider cannot maintain permission. Choose the exported file in device storage.");return;}
        // ActivityResult can arrive before onResume; bind only after verifying the same signed-in account.
        finishPicker(owner,uri,0);
    }
    private void finishPicker(String owner,Uri uri,int attempt){
        if(closed)return;
        if(!available()){
            if(attempt<30)handler.postDelayed(()->finishPicker(owner,uri,attempt+1),300);
            else {pickerOwner=null;if(!uri.toString().equals(prefs.getString("uri","")))release(uri.toString());}
            return;
        }
        context(current->{
            pickerOwner=null;
            if(!owner.equals(current)){if(!uri.toString().equals(prefs.getString("uri","")))release(uri.toString());return;}
            final String old=prefs.getString("uri","");
            if(!old.equals(uri.toString()))release(old);
            prefs.edit().putString("owner",owner).putString("uri",uri.toString()).remove("digest").apply();
            read(owner,true);
        });
    }
    private void release(String raw){
        if(raw==null||raw.isEmpty())return;
        try{activity.getContentResolver().releasePersistableUriPermission(Uri.parse(raw),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(RuntimeException ignored){}
    }
    private void disconnect(String owner){
        if(!owner.equals(prefs.getString("owner","")))return;
        invalidate();release(prefs.getString("uri",""));prefs.edit().clear().apply();
        status(owner,false,"Disconnected. Previously imported cases remain saved.");
    }
    private void read(String owner,boolean manual){
        if(!available()||busy||pickerOwner!=null)return;
        final String raw=uriFor(owner);if(raw.isEmpty())return;
        final String oldDigest=prefs.getString("digest","");
        final int g=generation;busy=true;status(owner,true,"Checking linked eCourts export…");
        io.execute(()->{
            try{
                byte[] bytes;
                try(InputStream stream=activity.getContentResolver().openInputStream(Uri.parse(raw));ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    if(stream==null)throw new IllegalStateException("Missing document");
                    byte[] buffer=new byte[8192];int n;
                    while((n=stream.read(buffer))!=-1){if(n==0)continue;if(out.size()+n>MAX_BYTES)throw new IllegalArgumentException("Large file");out.write(buffer,0,n);}
                    bytes=out.toByteArray();
                }
                StringBuilder hash=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))hash.append(String.format(java.util.Locale.ROOT,"%02x",b&0xff));
                final String digest=hash.toString();
                if(digest.equals(oldDigest)&&!manual){handler.post(()->{if(valid(owner,raw,g)){busy=false;status(owner,true,"Linked · No new export detected. Re-export My Cases in eCourts to sync new cases.");}});return;}
                final String payload=Base64.encodeToString(bytes,Base64.NO_WRAP);
                handler.post(()->{if(valid(owner,raw,g))begin(owner,raw,digest,payload,g);});
            }catch(Exception e){handler.post(()->{if(valid(owner,raw,g)){busy=false;status(owner,true,"Cannot read the linked export. Re-export in eCourts and reconnect if needed (maximum 5 MB).");}});}
        });
    }
    private boolean valid(String owner,String uri,int g){return available()&&busy&&g==generation&&uri.equals(uriFor(owner));}
    private void begin(String owner,String uri,String digest,String payload,int g){
        if(!valid(owner,uri,g))return;
        final String token=UUID.randomUUID().toString();
        web.evaluateJavascript("(function(){try{return window.aopCourtImportBegin("+q(owner)+","+q(token)+")}catch(e){return false}})()",r->{
            if(!valid(owner,uri,g))return;
            if(!"true".equals(r)){busy=false;status(owner,true,"Open the case list and tap Sync now after closing any editor.");return;}
            send(owner,uri,digest,payload,token,g,0);
        });
    }
    private void send(String owner,String uri,String digest,String payload,String token,int g,int offset){
        if(!valid(owner,uri,g))return;
        if(offset>=payload.length()){
            web.evaluateJavascript("(function(){try{return window.aopCourtImportFinish("+q(owner)+","+q(token)+")}catch(e){return false}})()",r->{
                if(!valid(owner,uri,g))return;if("true".equals(r))poll(owner,uri,digest,token,g,0);else{busy=false;status(owner,true,"Import was interrupted. Tap Sync now to retry.");}
            });return;
        }
        final int end=Math.min(payload.length(),offset+CHUNK);
        web.evaluateJavascript("(function(){try{return window.aopCourtImportChunk("+q(owner)+","+q(token)+","+q(payload.substring(offset,end))+")}catch(e){return false}})()",r->{
            if(!valid(owner,uri,g))return;if("true".equals(r))send(owner,uri,digest,payload,token,g,end);else{busy=false;status(owner,true,"Import was interrupted. Tap Sync now to retry.");}
        });
    }
    private void poll(String owner,String uri,String digest,String token,int g,int attempt){
        if(!valid(owner,uri,g))return;
        web.evaluateJavascript("(function(){try{return window.aopCourtImportResult("+q(owner)+","+q(token)+")}catch(e){return 'error'}})()",r->{
            if(!valid(owner,uri,g))return;String state=decodeString(r);
            if("success".equals(state)){prefs.edit().putString("digest",digest).apply();busy=false;}
            else if("saving".equals(state)&&attempt<120)handler.postDelayed(()->poll(owner,uri,digest,token,g,attempt+1),500);
            else{busy=false;if("saving".equals(state))status(owner,true,"Save has not yet been confirmed. Check Cases before syncing again.");}
        });
    }
}
