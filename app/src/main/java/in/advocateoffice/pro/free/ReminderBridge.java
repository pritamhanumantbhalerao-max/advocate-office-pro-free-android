package in.advocateoffice.pro.free;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.webkit.WebView;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.util.UUID;
import java.util.function.BooleanSupplier;

final class ReminderBridge {
    static final int PERMISSION=4431;
    private final Activity activity;private final WebView web;private final BooleanSupplier allowed;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean closed,permissionPending,grantedPending,enrolling,queuedOpen,wasOffice;
    private long lastCheck,lastRenewAttempt;private int epoch;
    private String pendingToken="",account="";
    ReminderBridge(Activity a,WebView w,BooleanSupplier g,boolean open){activity=a;web=w;allowed=g;queuedOpen=open;NativeReminders.channel(a);}
    private boolean valid(){return !closed&&!activity.isFinishing()&&!activity.isDestroyed()&&allowed.getAsBoolean();}
    private void toast(String s){Toast.makeText(activity,s,Toast.LENGTH_LONG).show();}
    private String decoded(String raw){try{Object v=new JSONTokener(raw).nextValue();return v instanceof String?(String)v:"";}catch(Exception e){return "";}}
    private static boolean uid(String s){return s.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");}
    private void getAccount(java.util.function.Consumer<String> consumer){
        if(!valid())return;final int job=epoch;
        web.evaluateJavascript("(window.aopOfficeReady===true&&!document.body.classList.contains('locked')&&window.cloud&&typeof window.cloud.userId==='string')?window.cloud.userId:''",raw->{
            if(!valid()||job!=epoch)return;String id=decoded(raw);if(uid(id)){account=id;consumer.accept(id);}
        });
    }
    private void publish(){
        if(!valid())return;
        boolean enabled=NativeReminders.enabled(activity)&&account.equals(NativeReminders.owner(activity));
        web.evaluateJavascript("if(typeof window.AOPNativeReminderState==='function')window.AOPNativeReminderState("+enabled+","+NativeReminders.permitted(activity)+","+enrolling+");",null);
        if(queuedOpen){web.evaluateJavascript("if(typeof window.AOPNativeReminderOpen==='function'){window.AOPNativeReminderOpen();true}else{false}",r->{if("true".equals(r))queuedOpen=false;});}
    }
    void refresh(){
        if(!valid()||System.currentTimeMillis()-lastCheck<2500)return;lastCheck=System.currentTimeMillis();
        getAccount(id->{
            if(NativeReminders.enabled(activity)&&!id.equals(NativeReminders.owner(activity)))NativeReminders.disable(activity,true);
            publish();
            if(grantedPending){grantedPending=false;begin(id,true);return;}
            if(!enrolling&&NativeReminders.enabled(activity)&&NativeReminders.permitted(activity)&&System.currentTimeMillis()-lastRenewAttempt>300000L&&System.currentTimeMillis()-NativeReminders.prefs(activity).getLong("renewed",0)>86400000L){lastRenewAttempt=System.currentTimeMillis();begin(id,false);}
        });
    }
    void open(){queuedOpen=true;lastCheck=0;refresh();}
    boolean command(Uri uri,boolean gesture){
        if(!"advpro".equals(uri.getScheme())||!"reminders".equals(uri.getHost()))return false;
        if(!gesture||!valid()||uri.getQuery()!=null||uri.getFragment()!=null||uri.getPort()!=-1||uri.getUserInfo()!=null)return true;
        String path=uri.getPath();getAccount(id->{
            if("/enable".equals(path)){
                if(enrolling||permissionPending)return;
                if(Build.VERSION.SDK_INT>=33&&activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
                    permissionPending=true;activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSION);return;
                }
                if(!NativeReminders.permitted(activity)){toast("Allow office notifications in Android Settings.");Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,activity.getPackageName());try{activity.startActivity(i);}catch(Exception ignored){}return;}
                begin(id,true);
            }else if("/disable".equals(path)){
                cancelEnrollment();NativeReminders.disable(activity,true);publish();toast("Daily reminders disabled.");
            }else if("/test".equals(path)){
                if(NativeReminders.enabled(activity)&&id.equals(NativeReminders.owner(activity))&&NativeReminders.permitted(activity))NativeReminders.test(activity);else toast("Enable daily reminders first.");
            }
        });return true;
    }
    void permissionResult(int request,int[] grants){
        if(request!=PERMISSION)return;permissionPending=false;
        if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED){grantedPending=true;lastCheck=0;refresh();}
        else{toast("Notification permission was not granted.");publish();}
    }
    private void begin(String id,boolean interactive){
        if(!valid()||enrolling||!NativeReminders.permitted(activity))return;
        if(NativeReminders.enabled(activity)&&!id.equals(NativeReminders.owner(activity)))NativeReminders.disable(activity,true);
        boolean existing=NativeReminders.enabled(activity);String token=existing?NativeReminders.token(activity):NativeReminders.newToken();
        String request=UUID.randomUUID().toString();pendingToken=existing?"":token;enrolling=true;final int job=++epoch;publish();
        String js="typeof window.AOPNativeReminderEnroll==='function'&&window.AOPNativeReminderEnroll("+JSONObject.quote(token)+","+JSONObject.quote(request)+")";
        web.evaluateJavascript(js,r->{if(job!=epoch||!valid())return;if(!"true".equals(r)){finish(false,interactive,id,token,job);return;}poll(id,token,request,job,interactive,0);});
    }
    private void poll(String id,String token,String request,int job,boolean interactive,int attempts){
        handler.postDelayed(()->{
            if(job!=epoch||!valid()){if(job==epoch)cancelEnrollment();return;}
            if(attempts>=36){finish(false,interactive,id,token,job);return;}
            web.evaluateJavascript("typeof window.AOPNativeReminderEnrollmentResult==='function'?window.AOPNativeReminderEnrollmentResult("+JSONObject.quote(request)+"):'failed'",raw->{
                if(job!=epoch||!valid())return;String s=decoded(raw);
                if("ok".equals(s))finish(true,interactive,id,token,job);else if("failed".equals(s))finish(false,interactive,id,token,job);else poll(id,token,request,job,interactive,attempts+1);
            });
        },350);
    }
    private void finish(boolean ok,boolean interactive,String id,String token,int job){
        if(job!=epoch||!valid())return;
        enrolling=false;pendingToken="";
        if(ok){NativeReminders.saveEnrollment(activity,id,token);if(interactive){toast("Daily reminders enabled for 7 AM.");NativeReminders.test(activity);}}
        else{if(!token.equals(NativeReminders.token(activity)))NativeReminders.revokeAsync(token);if(interactive)toast("Could not enable reminders. Check your connection and sign in again.");}
        publish();
    }
    private void cancelEnrollment(){epoch++;enrolling=false;if(!pendingToken.isEmpty())NativeReminders.revokeAsync(pendingToken);pendingToken="";}
    void pageStarted(String url){
        grantedPending=false;cancelEnrollment();lastCheck=0;Uri u=Uri.parse(url);String p=u.getPath();
        if(wasOffice&&"/login.html".equals(p))NativeReminders.disable(activity,true);
        wasOffice="/office.html".equals(p);account="";
    }
    void paused(){cancelEnrollment();}
    void destroy(){closed=true;cancelEnrollment();handler.removeCallbacksAndMessages(null);}
}
