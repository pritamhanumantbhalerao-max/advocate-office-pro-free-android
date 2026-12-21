package in.advocateoffice.pro.free;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class DailyReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null)return;
        Context app=context.getApplicationContext();String action=intent.getAction();
        if(NativeReminders.ACTION_DAILY.equals(action)){
            if(!NativeReminders.enabled(app))return;
            NativeReminders.schedule(app,false);
            PendingResult pending=goAsync();
            new Thread(()->{try{NativeReminders.deliver(app);}finally{pending.finish();}},"office-daily-reminder").start();
        }else if(Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)){
            NativeReminders.schedule(app,true);
        }
    }
}
