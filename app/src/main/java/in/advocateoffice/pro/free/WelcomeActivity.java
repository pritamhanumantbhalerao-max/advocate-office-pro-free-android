package in.advocateoffice.pro.free;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

/** Native advertising surface, separate from the authenticated office. */
public final class WelcomeActivity extends Activity {
    private final boolean test = "test".equals(BuildConfig.ADS_MODE);
    private final boolean live = "live".equals(BuildConfig.ADS_MODE);
    private AdView banner;
    private boolean leaving, requesting;
    private ConsentInformation consent;
    private TextView status;
    private Button retry, privacy;
    private LinearLayout slot;

    private static final int NAVY=0xff0B192B, PANEL=0xff14283D, GOLD=0xffE4BE75,
            INK=0xff0B192B, WHITE=0xffF7F5F0, MUTED=0xffB7C5D5, BORDER=0xff33465B;
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private boolean available() { return !leaving && !isFinishing() && !isDestroyed(); }
    private TextView label(String value, int sp, int color) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(sp);
        view.setTextColor(color); view.setGravity(Gravity.CENTER); return view;
    }
    private android.graphics.drawable.GradientDrawable shape(int color, int radius, int stroke) {
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); if(stroke!=0)d.setStroke(dp(1),stroke); return d;
    }
    private Button action(String value, boolean primary) {
        Button b=new Button(this); b.setText(value); b.setAllCaps(false); b.setTextSize(16);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));
        b.setTextColor(primary?INK:WHITE); b.setMinHeight(dp(54)); b.setMinimumHeight(dp(54));
        b.setPadding(dp(16),dp(12),dp(16),dp(12)); b.setElevation(0); b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(primary?0x330B192B:0x33FFFFFF),
            shape(primary?GOLD:PANEL,14,primary?0:BORDER),shape(Color.WHITE,14,0)));
        return b;
    }
    private void add(LinearLayout parent, View view, int top) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(top); parent.addView(view,lp);
    }
    private void configureBars(ScrollView scroll) {
        android.view.Window w=getWindow();
        w.setStatusBarColor(Color.TRANSPARENT); w.setNavigationBarColor(Color.TRANSPARENT);
        if(android.os.Build.VERSION.SDK_INT>=29) {
            w.setStatusBarContrastEnforced(false); w.setNavigationBarContrastEnforced(false);
        }
        if(android.os.Build.VERSION.SDK_INT>=30) {
            w.setDecorFitsSystemWindows(false);
            android.view.WindowInsetsController c=w.getDecorView().getWindowInsetsController();
            if(c!=null)c.setSystemBarsAppearance(0,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            else scroll.post(() -> {
                if (!available()) return;
                android.view.WindowInsetsController attached=scroll.getWindowInsetsController();
                if(attached!=null)attached.setSystemBarsAppearance(0,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            });
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        scroll.setOnApplyWindowInsetsListener((v,insets)-> {
            int l,t,r,b;
            if(android.os.Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets i=insets.getInsets(android.view.WindowInsets.Type.systemBars() |
                    android.view.WindowInsets.Type.displayCutout());
                l=i.left;t=i.top;r=i.right;b=i.bottom;
            } else {
                l=insets.getSystemWindowInsetLeft();t=insets.getSystemWindowInsetTop();
                r=insets.getSystemWindowInsetRight();b=insets.getSystemWindowInsetBottom();
            }
            v.setPadding(l,t,r,b); return insets;
        });
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(NAVY); scroll.setFillViewport(true);
        scroll.setClipToPadding(true); scroll.setVerticalScrollBarEnabled(false);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        frame.setPadding(dp(12),dp(24),dp(12),dp(28));
        scroll.addView(frame,new ScrollView.LayoutParams(-1,-2));
        LinearLayout page=new LinearLayout(this) {
            @Override protected void onMeasure(int widthSpec,int heightSpec) {
                int width=Math.min(View.MeasureSpec.getSize(widthSpec),dp(560));
                super.onMeasure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),heightSpec);
            }
        };
        page.setOrientation(LinearLayout.VERTICAL);page.setGravity(Gravity.CENTER_HORIZONTAL);
        frame.addView(page,new android.widget.FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));

        android.widget.ImageView mark=new android.widget.ImageView(this);
        mark.setImageResource(R.drawable.office_mark); mark.setBackground(shape(PANEL,24,BORDER));
        mark.setPadding(dp(8),dp(8),dp(8),dp(8));mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(mark,new LinearLayout.LayoutParams(dp(88),dp(88)));
        TextView edition=label("LEGAL PRACTICE MANAGEMENT",11,GOLD);
        edition.setLetterSpacing(0.12f);edition.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));
        add(page,edition,20);
        TextView title=label("Advocate Office PRO",30,WHITE);
        title.setTypeface(android.graphics.Typeface.create("serif",android.graphics.Typeface.BOLD));
        add(page,title,8);
        TextView subtitle=label("Your practice. Organized.",16,MUTED); add(page,subtitle,8);

        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(shape(PANEL,20,BORDER));card.setPadding(dp(16),dp(20),dp(16),dp(16));
        add(page,card,28);
        TextView heading=label("Your office",21,WHITE);
        heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));heading.setGravity(Gravity.START);
        add(card,heading,0);
        TextView details=label("Access your cases, clients, invoices and court reminders in your existing workspace.",14,MUTED);
        details.setGravity(Gravity.START);details.setLineSpacing(dp(3),1);add(card,details,8);
        Button office=action("Open your office",true);add(card,office,20);
        office.setOnClickListener(v -> {
            try {
                startActivity(new Intent(this,com.google.androidbrowserhelper.trusted.LauncherActivity.class));
                leaving=true;removeBanner();finish();
            } catch(android.content.ActivityNotFoundException e) {
                android.widget.Toast.makeText(this,"Unable to open the office. Please try again.",android.widget.Toast.LENGTH_LONG).show();
            }
        });
        Button info=action("Privacy information",false);add(card,info,10);
        info.setOnClickListener(v -> {
            try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://advocate-office-pro-free-info.onrender.com/app-privacy.html")));}
            catch (android.content.ActivityNotFoundException e) {android.widget.Toast.makeText(this,"Open the website to review privacy information.",android.widget.Toast.LENGTH_LONG).show();}
        });
        TextView foot=label("Free edition  •  Office workspace stays ad-free",12,MUTED);add(page,foot,16);
        if (test || live) {
            status=label(test?"Google test ads":"Advertisements",12,MUTED);add(page,status,28);
            TextView notice=label(test?"Demo ads only · No earnings":"Ads are limited to this welcome screen.",12,MUTED);
            add(page,notice,4);
            retry=action(test?"Load test banner":"Retry ad",false);add(page,retry,10);
            retry.setOnClickListener(v -> {if(test)loadBanner();else refreshConsent();});
            if(live)retry.setVisibility(View.GONE);
            privacy=action("Advertising privacy choices",false);privacy.setVisibility(View.GONE);add(page,privacy,8);
            privacy.setOnClickListener(v -> {
                if (!live || consent==null) return;
                removeBanner();requesting=true;privacy.setEnabled(false);
                UserMessagingPlatform.showPrivacyOptionsForm(this,error -> {
                    if(!available())return;
                    requesting=false;privacy.setEnabled(true);
                    if(error==null && consent.canRequestAds())loadBanner();
                    else unavailable("Ads unavailable. You can still open your office.");
                });
            });
            slot=new LinearLayout(this);slot.setGravity(Gravity.CENTER);add(page,slot,12);
        }
        // Install the decor before accessing its WindowInsetsController.
        // On Android 16 PhoneWindow.getInsetsController() can throw if decor is not created.
        setContentView(scroll);
        configureBars(scroll);
        scroll.requestApplyInsets();
        if(live)refreshConsent();
    }
    private void refreshConsent() {
        if(!available() || requesting || !live)return;
        requesting=true;retry.setVisibility(View.GONE);status.setText("Checking advertising privacy choices…");
        consent=UserMessagingPlatform.getConsentInformation(this);
        consent.requestConsentInfoUpdate(this,new ConsentRequestParameters.Builder().build(),() -> {
            if(!available())return;
            privacy.setVisibility(consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED?View.VISIBLE:View.GONE);
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(this,error -> {
                if(!available())return;
                requesting=false;
                privacy.setVisibility(consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED?View.VISIBLE:View.GONE);
                if(error==null && consent.canRequestAds())loadBanner();
                else unavailable("Ads unavailable. You can still open your office.");
            });
        },error -> {if(available()){requesting=false;unavailable("Ads unavailable. You can still open your office.");}});
    }
    private void loadBanner() {
        if(!available() || requesting || banner!=null || (!test && (!live || consent==null || !consent.canRequestAds())))return;
        requesting=true;retry.setVisibility(View.GONE);status.setText(test?"Loading Google test banner…":"Loading advertisement…");
        MobileAds.initialize(this,result -> runOnUiThread(() -> {
            if(!available())return;
            requesting=false;
            if(live && (consent==null || !consent.canRequestAds())) {unavailable("Ads unavailable.");return;}
            int width=(int)(slot.getWidth()/getResources().getDisplayMetrics().density);
            if(width<250){unavailable("Advertisement unavailable at this screen width.");return;}
            banner=new AdView(this);banner.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this,width));banner.setAdUnitId(BuildConfig.ADS_BANNER_ID);
            banner.setAdListener(new AdListener(){
                @Override public void onAdLoaded(){if(available())status.setText(test?"Google test banner":"Advertisement");}
                @Override public void onAdFailedToLoad(LoadAdError error){if(available()){removeBanner();unavailable("Ad unavailable. You can still open your office.");}}
            });
            slot.addView(banner);banner.loadAd(new AdRequest.Builder().build());
        }));
    }
    private void unavailable(String message){status.setText(message);retry.setVisibility(View.VISIBLE);retry.setEnabled(true);}
    private void removeBanner(){if(banner!=null){if(banner.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)banner.getParent()).removeView(banner);banner.destroy();banner=null;}}
    @Override protected void onPause(){if(banner!=null)banner.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(banner!=null)banner.resume();}
    @Override protected void onDestroy(){leaving=true;removeBanner();super.onDestroy();}
}

