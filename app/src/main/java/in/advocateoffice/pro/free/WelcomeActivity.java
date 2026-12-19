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

    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private boolean available() { return !leaving && !isFinishing() && !isDestroyed(); }
    private TextView label(String value, int sp, int color) {
        TextView view = new TextView(this);view.setText(value);view.setTextSize(sp);view.setTextColor(color);return view;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(20,40,58));
        getWindow().setNavigationBarColor(Color.rgb(20,40,58));
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16),dp(48),dp(16),dp(24));
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setBackgroundColor(Color.rgb(244,246,250));
        scroll.addView(page);
        TextView title = label("Advocate Office PRO",28,Color.rgb(20,40,58));title.setGravity(Gravity.CENTER);page.addView(title);
        TextView subtitle = label("Free legal practice manager",17,Color.DKGRAY);
        subtitle.setPadding(0,dp(8),0,dp(20));page.addView(subtitle);
        Button office = new Button(this);office.setText("Open your office");page.addView(office,new LinearLayout.LayoutParams(-1,dp(56)));
        office.setOnClickListener(v -> {leaving=true;removeBanner();startActivity(new Intent(this,com.google.androidbrowserhelper.trusted.LauncherActivity.class));finish();});
        Button info = new Button(this);info.setText("Privacy information");page.addView(info);
        info.setOnClickListener(v -> {
            try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://advocate-office-pro-free-info.onrender.com/app-privacy.html")));}
            catch (android.content.ActivityNotFoundException e) {android.widget.Toast.makeText(this,"Open the website to review privacy information.",android.widget.Toast.LENGTH_LONG).show();}
        });
        if (test || live) {
            status=label(test?"Test advertisements (optional)":"Advertisements",15,Color.DKGRAY);
            status.setPadding(0,dp(28),0,dp(8));page.addView(status);
            TextView notice=label(test?"Google demo ads only. No earnings. Your office stays ad-free.":"Advertising is limited to this welcome screen. Your office stays ad-free.",14,Color.DKGRAY);
            notice.setGravity(Gravity.CENTER);page.addView(notice);
            retry=new Button(this);retry.setText(test?"Load test banner":"Retry ad");page.addView(retry);
            retry.setOnClickListener(v -> { if(test)loadBanner();else refreshConsent(); });
            if(live) retry.setVisibility(View.GONE);
            privacy=new Button(this);privacy.setText("Advertising privacy choices");privacy.setVisibility(View.GONE);page.addView(privacy);
            privacy.setOnClickListener(v -> {
                if (!live || consent==null) return;
                removeBanner();
                requesting=true;privacy.setEnabled(false);
                UserMessagingPlatform.showPrivacyOptionsForm(this,error -> {
                    if(!available())return;
                    requesting=false;privacy.setEnabled(true);
                    if(error==null && consent.canRequestAds())loadBanner();
                    else unavailable("Ads unavailable. You can still open your office.");
                });
            });
            slot=new LinearLayout(this);slot.setGravity(Gravity.CENTER);page.addView(slot,new LinearLayout.LayoutParams(-1,-2));
        }
        setContentView(scroll);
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
            int width=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density)-32;
            if(width<320){unavailable("Advertisement unavailable at this screen width.");return;}
            banner=new AdView(this);banner.setAdSize(AdSize.BANNER);banner.setAdUnitId(BuildConfig.ADS_BANNER_ID);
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
