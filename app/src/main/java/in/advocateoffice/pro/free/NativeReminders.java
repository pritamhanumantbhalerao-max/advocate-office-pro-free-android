package in.advocateoffice.pro.free;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Base64;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

final class NativeReminders {
    static final String ACTION_DAILY="in.advocateoffice.pro.free.DAILY_OFFICE_REMINDER";
    static final String CHANNEL="daily_office_reminders";
    static final String PREFS="daily_reminders_v1";
    static final String OPEN="open_daily_reminders";
    static final int DAILY_ID=21041, TEST_ID=21042;
    private static final TimeZone IST=TimeZone.getTimeZone("Asia/Kolkata");
    private static final String ENDPOINT="https://bucwzyettrqfudcmmzlt.supabase.co/functions/v1/native-daily-reminders";
    private static final String API_KEY="sb_publishable_ZY1D0FpfdxTaQX6xSM-_FA_3cdYgi42";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    static String token(Context c){return prefs(c).getString("device_token","");}
    static String owner(Context c){return prefs(c).getString("owner","");}
    static boolean enabled(Context c){return token(c).matches("[A-Za-z0-9_-]{43}")&&!owner(c).isEmpty();}
    static String newToken(){byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);return Base64.encodeToString(bytes,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);}
    static String today(){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setTimeZone(IST);return f.format(new Date());}
    static long nextAlarm(long now,boolean catchUp,String lastDay){
        Calendar cal=Calendar.getInstance(IST,Locale.US);cal.setTimeInMillis(now);
        int hour=cal.get(Calendar.HOUR_OF_DAY);
        SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setTimeZone(IST);
        String day=f.format(new Date(now));
        cal.set(Calendar.HOUR_OF_DAY,7);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
        if(cal.getTimeInMillis()<=now){
            if(catchUp&&hour<21&&!day.equals(lastDay))return now+30000;
            cal.add(Calendar.DATE,1);
        }
        return cal.getTimeInMillis();
    }
    static void channel(Context c){
        if(Build.VERSION.SDK_INT>=26){NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm!=null){
            NotificationChannel ch=new NotificationChannel(CHANNEL,"Daily office reminders",NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Saved court hearings and pending office tasks");ch.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);nm.createNotificationChannel(ch);
        }}
    }
    static boolean permitted(Context c){
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
        NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm==null||!nm.areNotificationsEnabled())return false;
        if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=nm.getNotificationChannel(CHANNEL);if(ch!=null&&ch.getImportance()==NotificationManager.IMPORTANCE_NONE)return false;}
        return true;
    }
    private static PendingIntent alarmIntent(Context c){
        Intent i=new Intent(c,DailyReminderReceiver.class).setAction(ACTION_DAILY);
        return PendingIntent.getBroadcast(c,DAILY_ID,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c,boolean catchUp){
        if(!enabled(c))return;
        AlarmManager a=c.getSystemService(AlarmManager.class);if(a==null)return;
        long at=nextAlarm(System.currentTimeMillis(),catchUp,prefs(c).getString("last_day",""));
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarmIntent(c));
    }
    static void saveEnrollment(Context c,String uid,String device){
        String old=token(c);
        SharedPreferences.Editor e=prefs(c).edit().putString("owner",uid).putString("device_token",device).putLong("renewed",System.currentTimeMillis());
        if(!old.equals(device))e.remove("last_day");
        e.apply();channel(c);schedule(c,old.equals(device));
        if(!old.isEmpty()&&!old.equals(device))revokeAsync(old);
    }
    static void disable(Context c,boolean revoke){
        String t=token(c);
        prefs(c).edit().clear().apply();
        AlarmManager a=c.getSystemService(AlarmManager.class);if(a!=null)a.cancel(alarmIntent(c));
        NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm!=null){nm.cancel(DAILY_ID);nm.cancel(TEST_ID);}
        if(revoke&&!t.isEmpty())revokeAsync(t);
    }
    static void revokeAsync(String token){
        if(token==null||!token.matches("[A-Za-z0-9_-]{43}"))return;
        new Thread(()->{try{call("revoke",token);}catch(Exception ignored){}},"reminder-revoke").start();
    }
    static final class Reply {final int code;final JSONObject body;Reply(int c,JSONObject b){code=c;body=b;}}
    static Reply call(String action,String token)throws Exception {
        HttpsURLConnection c=(HttpsURLConnection)new URL(ENDPOINT).openConnection();
        try{c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(3500);c.setReadTimeout(3500);c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("apikey",API_KEY);c.setRequestProperty("Authorization","Bearer "+token);
            byte[] data=new JSONObject().put("action",action).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(data.length);try(java.io.OutputStream out=c.getOutputStream()){out.write(data);}
            int code=c.getResponseCode();if(code!=200)return new Reply(code,new JSONObject());
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(out.size()+n>4096)throw new java.io.IOException("Response too large");out.write(b,0,n);}
                return new Reply(code,new JSONObject(out.toString("UTF-8")));
            }
        }finally{c.disconnect();}
    }
    @android.annotation.SuppressLint("MissingPermission")
    static boolean post(Context c,String title,String text,int id){
        channel(c);if(!permitted(c))return false;
        NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm==null)return false;
        Intent open=new Intent(c,OfficeActivity.class).putExtra(OPEN,true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi=PendingIntent.getActivity(c,DAILY_ID,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder pb=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
        Notification pub=pb.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Advocate Office PRO").setContentText("Open your office for reminders.").setVisibility(Notification.VISIBILITY_PUBLIC).build();
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text)
          .setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(pi).setAutoCancel(true)
          .setPublicVersion(pub).setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_REMINDER);
        if(Build.VERSION.SDK_INT<26)b.setPriority(Notification.PRIORITY_DEFAULT).setDefaults(Notification.DEFAULT_SOUND);
        try{nm.notify(id,b.build());return true;}catch(SecurityException e){return false;}
    }
    static void test(Context c){post(c,"Advocate Office PRO","Test notification · Daily office reminders are enabled.",TEST_ID);}
    static int count(JSONObject j,String key)throws Exception{int n=j.getInt(key);if(n<0||n>100000)throw new Exception("Invalid counts");return n;}
    static void deliver(Context c){
        String t=token(c),day=today();if(!enabled(c)||!permitted(c)||day.equals(prefs(c).getString("last_day","")))return;
        try{
            Reply r=call("counts",t);if(!t.equals(token(c)))return;
            if(r.code==401||r.code==403){disable(c,false);post(c,"Reconnect reminders","Open Advocate Office PRO, sign in and enable daily reminders again.",DAILY_ID);return;}
            if(r.code!=200||!day.equals(r.body.optString("day")))throw new Exception("No fresh reminder data");
            int h=count(r.body,"hearings"),tom=count(r.body,"tomorrow"),p=count(r.body,"pending"),due=count(r.body,"due");
            if(due>p)throw new Exception("Invalid counts");
            if(h>0||tom>0||p>0)post(c,"Daily court & task reminders","Today: "+h+" hearings · Tomorrow: "+tom+" hearings\nPending tasks: "+p+" ("+due+" due / overdue)\nOpen your office to verify saved dates.",DAILY_ID);
            if(t.equals(token(c)))prefs(c).edit().putString("last_day",day).apply();
        }catch(Exception ex){
            if(t.equals(token(c))&&permitted(c)){
                post(c,"Daily office reminder","Could not refresh saved cases or tasks. Open your office to check today's work.",DAILY_ID);
                prefs(c).edit().putString("last_day",day).apply();
            }
        }
    }
}
