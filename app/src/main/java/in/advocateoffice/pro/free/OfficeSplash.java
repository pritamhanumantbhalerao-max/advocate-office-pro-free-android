package in.advocateoffice.pro.free;

import android.app.Activity;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Native launch overlay. The WebView loads behind it immediately; no fixed
 * long timer, no login changes, and no advertising while it is displayed. */
final class OfficeSplash {
    private static final int NAVY=0xff101f34, GOLD=0xffe4be75, WHITE=0xfff8fafc, MUTED=0xffb8cada;
    private final FrameLayout shell, overlay;
    private final View office;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final long started=SystemClock.elapsedRealtime();
    private final boolean animated;
    private final FrameLayout mark;
    private final LinearLayout title;
    private final float density;
    private boolean dismissing,finished;
    private final Runnable timeout;

    OfficeSplash(Activity activity,FrameLayout shell,View office,Runnable onSlowLoad) {
        this.shell=shell;this.office=office;density=activity.getResources().getDisplayMetrics().density;
        animated=Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled();
        boolean compact=activity.getResources().getConfiguration().screenHeightDp<420;
        overlay=new FrameLayout(activity);
        overlay.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{NAVY,0xff1b3a54,0xff0b192b}));
        overlay.setClickable(true);
        office.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        overlay.setOnApplyWindowInsetsListener((v,i)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        LinearLayout content=new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER);
        content.setPadding(dp(20),dp(14),dp(20),dp(14));
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);
        overlay.addView(content,cp);
        mark=new FrameLayout(activity);
        int markSize=compact?dp(74):dp(106);
        mark.setBackground(shape(0xff20384f,dp(26),0xffa58958));
        mark.setElevation(dp(5));
        ImageView icon=new ImageView(activity);icon.setImageResource(R.drawable.office_mark);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int iconSize=compact?dp(62):dp(84);
        mark.addView(icon,new FrameLayout.LayoutParams(iconSize,iconSize,Gravity.CENTER));
        content.addView(mark,new LinearLayout.LayoutParams(markSize,markSize));
        title=new LinearLayout(activity);title.setOrientation(LinearLayout.VERTICAL);title.setGravity(Gravity.CENTER);
        TextView app=new TextView(activity);app.setText("Advocate Office PRO");app.setTextColor(WHITE);
        app.setGravity(Gravity.CENTER);app.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        app.setTextSize(compact?25:28);app.setMaxLines(2);title.addView(app,new LinearLayout.LayoutParams(-1,-2));
        TextView edition=new TextView(activity);edition.setText("FREE EDITION");edition.setLetterSpacing(.12f);edition.setTextSize(11);
        edition.setTextColor(GOLD);edition.setGravity(Gravity.CENTER);LinearLayout.LayoutParams e=new LinearLayout.LayoutParams(-1,-2);e.topMargin=dp(7);title.addView(edition,e);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(compact?15:23);content.addView(title,tp);
        if(animated){
            ProgressBar progress=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);
            progress.setIndeterminate(true);progress.setIndeterminateTintList(ColorStateList.valueOf(GOLD));
            progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(108),dp(4));pp.topMargin=dp(compact?16:28);content.addView(progress,pp);
        }
        TextView loading=new TextView(activity);loading.setText("Opening your office…");loading.setTextColor(MUTED);loading.setTextSize(12);
        loading.setGravity(Gravity.CENTER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);content.addView(loading,lp);
        shell.addView(overlay,new FrameLayout.LayoutParams(-1,-1));overlay.requestApplyInsets();
        if(animated){
            mark.setAlpha(0f);mark.setScaleX(.86f);mark.setScaleY(.86f);mark.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(420).start();
            title.setAlpha(0f);title.setTranslationY(dp(9));title.animate().alpha(1f).translationY(0).setStartDelay(70).setDuration(340).start();
        }
        timeout=()->{
            if(finished||dismissing)return;
            onSlowLoad.run();
            dismiss(false);
        };
        handler.postDelayed(timeout,7000);
    }
    private int dp(int x){return Math.round(x*density);}
    private GradientDrawable shape(int fill,int radius,int border){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(radius);d.setStroke(dp(1),border);return d;}
    boolean showing(){return !finished;}
    void finish(){
        if(finished||dismissing)return;
        handler.removeCallbacks(timeout);
        long remaining=animated?Math.max(0,480-(SystemClock.elapsedRealtime()-started)):0;
        handler.postDelayed(()->dismiss(animated),remaining);
    }
    void fail(){dismiss(false);}
    private void dismiss(boolean fade){
        if(finished||dismissing)return;dismissing=true;handler.removeCallbacksAndMessages(null);
        mark.animate().cancel();title.animate().cancel();
        if(fade)overlay.animate().alpha(0f).setDuration(170).withEndAction(this::remove).start();
        else remove();
    }
    private void remove(){
        if(finished)return;finished=true;overlay.animate().cancel();shell.removeView(overlay);
        office.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    void destroy(){handler.removeCallbacksAndMessages(null);mark.animate().cancel();title.animate().cancel();remove();}
}
