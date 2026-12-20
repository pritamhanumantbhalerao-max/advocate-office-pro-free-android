package in.advocateoffice.pro.free;

import android.app.Activity;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

/** Native ads receive no office URL, identifiers, records, or WebView data.
 * One adaptive banner at a time; interstitials only at guide chapter boundaries.
 */
final class NativeAds {
    private static final boolean TEST="test".equals(BuildConfig.ADS_MODE);
    private static final boolean LIVE="live".equals(BuildConfig.ADS_MODE);
    private static final long INTERVAL_MS=120_000, FIRST_DELAY_MS=30_000, WINDOW_MS=1_200_000;
    private static long lastInterstitial=-INTERVAL_MS, windowStart=0;
    private static int shownInWindow=0;
    private final Activity activity;
    private final boolean interstitialEnabled;
    private final LinearLayout panel, slot;
    private final TextView label;
    private final Button privacy;
    private AdView banner;
    private InterstitialAd interstitial;
    private ConsentInformation consent;
    private boolean enabled, resumed, destroyed, initializing, initialized, consentRequested,
        consentReady, bannerLoaded, bannerResumed, loadingInterstitial, fullscreen, allowing;
    private long lastBannerAttempt=-60_000, lastInterstitialAttempt=-60_000, loadedAt=0;
    private final long openedAt=SystemClock.elapsedRealtime();
    private int chapterTransitions=0;
    private int bannerWidth=0;

    NativeAds(Activity a, LinearLayout parent, boolean interstitials) {
        activity=a; interstitialEnabled=interstitials;
        panel=new LinearLayout(a);panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(8),dp(12),dp(8),dp(8));panel.setBackgroundColor(0xff14283d);
        label=new TextView(a);label.setTextColor(0xffb7c5d5);label.setTextSize(11);
        label.setText(TEST?"Google test advertisement":"Advertisement");label.setGravity(Gravity.CENTER);
        panel.addView(label,new LinearLayout.LayoutParams(-1,-2));
        slot=new LinearLayout(a);slot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams adParams=new LinearLayout.LayoutParams(-1,-2);adParams.topMargin=dp(6);
        panel.addView(slot,adParams);
        privacy=new Button(a);privacy.setText("Advertising privacy choices");privacy.setAllCaps(false);
        privacy.setVisibility(View.GONE);panel.addView(privacy,new LinearLayout.LayoutParams(-1,-2));
        privacy.setOnClickListener(v->showPrivacy());
        parent.addView(panel,new LinearLayout.LayoutParams(-1,-2));panel.setVisibility(View.GONE);
        parent.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int width=(int)((r-l-parent.getPaddingLeft()-parent.getPaddingRight()-dp(16))/activity.getResources().getDisplayMetrics().density);
            if(width>=250 && width!=bannerWidth) {
                bannerWidth=width;
                if(banner!=null){dropBanner();lastBannerAttempt=-60_000;}
                maybeLoad();
            }
        });
    }
    private int dp(int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
    private boolean usable(){return !destroyed && !activity.isFinishing() && !activity.isDestroyed();}
    private boolean canRequest(){return TEST || LIVE && consentReady && consent!=null && consent.canRequestAds();}
    void setEligible(boolean eligible) {
        enabled=eligible && (TEST||LIVE);
        if(!enabled){panel.setVisibility(View.GONE);setBannerResumed(false);return;}
        maybeLoad();
        updateVisibility();
    }
    void resume(){resumed=true;maybeLoad();updateVisibility();}
    void pause(){resumed=false;panel.setVisibility(View.GONE);setBannerResumed(false);}
    void destroy(){destroyed=true;dropBanner();interstitial=null;}
    private void updateVisibility(){
        boolean show=usable() && enabled && resumed && !fullscreen && canRequest() && bannerLoaded;
        boolean privacyRequired=usable() && enabled && resumed && LIVE && consent!=null &&
            consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
        privacy.setVisibility(privacyRequired?View.VISIBLE:View.GONE);
        slot.setVisibility(show?View.VISIBLE:View.GONE);
        label.setVisibility(show?View.VISIBLE:View.GONE);
        panel.setVisibility(show||privacyRequired?View.VISIBLE:View.GONE);
        setBannerResumed(show);
    }
    private void setBannerResumed(boolean value){
        if(banner==null){bannerResumed=false;return;}
        if(bannerResumed==value)return;
        bannerResumed=value;if(value)banner.resume();else banner.pause();
    }
    private void maybeLoad(){
        if(!usable()||!enabled||!resumed||fullscreen)return;
        if(LIVE && !consentReady) {
            if(!consentRequested)requestConsent();
            return;
        }
        if(!canRequest())return;
        if(!initialized){
            if(initializing)return;
            initializing=true;
            new Thread(()->MobileAds.initialize(activity,status->activity.runOnUiThread(()->{
                if(!usable())return;
                initializing=false;initialized=true;maybeLoad();
            })),"aop-ads-init").start();
            return;
        }
        long now=SystemClock.elapsedRealtime();
        if(banner==null && bannerWidth>=250 && now-lastBannerAttempt>=60_000){
            lastBannerAttempt=now;
            final AdView ad=new AdView(activity);
            banner=ad;bannerLoaded=false;bannerResumed=true;
            ad.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity,bannerWidth));
            ad.setAdUnitId(interstitialEnabled?BuildConfig.ADS_BANNER_ID:BuildConfig.ADS_OFFICE_BANNER_ID);
            ad.setAdListener(new AdListener(){
                @Override public void onAdLoaded(){if(usable() && banner==ad){bannerLoaded=true;updateVisibility();android.util.Log.i("AOPAds","Adaptive banner loaded");}}
                @Override public void onAdFailedToLoad(LoadAdError error){if(usable() && banner==ad){dropBanner();updateVisibility();}}
            });
            slot.addView(ad);
            ad.loadAd(new AdRequest.Builder().build());
        }
        if(interstitialEnabled && interstitial!=null && now-loadedAt>=3_300_000)interstitial=null;
        if(interstitialEnabled && interstitial==null && !loadingInterstitial && now-lastInterstitialAttempt>=60_000){
            lastInterstitialAttempt=now;loadingInterstitial=true;
            InterstitialAd.load(activity,BuildConfig.ADS_INTERSTITIAL_ID,new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback(){
                    @Override public void onAdLoaded(InterstitialAd ad){
                        loadingInterstitial=false;if(usable()&&canRequest()){interstitial=ad;loadedAt=SystemClock.elapsedRealtime();android.util.Log.i("AOPAds","Interstitial loaded");}
                    }
                    @Override public void onAdFailedToLoad(LoadAdError error){loadingInterstitial=false;interstitial=null;}
                });
        }
    }
    private void dropBanner(){
        if(banner!=null){slot.removeView(banner);banner.destroy();banner=null;}
        bannerLoaded=false;bannerResumed=false;
    }
    private void requestConsent(){
        consentRequested=true;consent=UserMessagingPlatform.getConsentInformation(activity);
        consent.requestConsentInfoUpdate(activity,new ConsentRequestParameters.Builder().build(),()->{
            if(!usable())return;
            if(!enabled||!resumed){consentRequested=false;return;}
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity,error->{
                if(!usable())return;
                consentReady=error==null && consent.canRequestAds();
                updateVisibility();if(consentReady)maybeLoad();
            });
        },error->{if(usable()){consentReady=false;updateVisibility();}});
    }
    private void showPrivacy(){
        if(!LIVE||consent==null||!usable()||allowing)return;
        allowing=true;dropBanner();interstitial=null;consentReady=false;updateVisibility();
        UserMessagingPlatform.showPrivacyOptionsForm(activity,error->{
            if(!usable())return;allowing=false;
            consentReady=error==null && consent.canRequestAds();
            lastBannerAttempt=-60_000;lastInterstitialAttempt=-60_000;
            updateVisibility();maybeLoad();
        });
    }
    /** Only called by an explicit Next guide action. Never delays an unavailable ad. */
    void nextChapter(Runnable proceed){
        if(fullscreen)return;
        chapterTransitions++;
        long now=SystemClock.elapsedRealtime();
        if(now-windowStart>=WINDOW_MS){windowStart=now;shownInWindow=0;}
        if(!usable()||!enabled||!resumed||!canRequest()||interstitial==null||chapterTransitions<2||
           now-openedAt<FIRST_DELAY_MS||now-lastInterstitial<INTERVAL_MS||shownInWindow>=3||
           now-loadedAt>=3_300_000){
            proceed.run();maybeLoad();return;
        }
        final InterstitialAd ad=interstitial;interstitial=null;fullscreen=true;
        final boolean[] completed={false};
        Runnable done=()->{
            if(completed[0])return;completed[0]=true;fullscreen=false;
            if(usable()){proceed.run();updateVisibility();maybeLoad();}
        };
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            @Override public void onAdShowedFullScreenContent(){lastInterstitial=SystemClock.elapsedRealtime();shownInWindow++;chapterTransitions=0;}
            @Override public void onAdDismissedFullScreenContent(){done.run();}
            @Override public void onAdFailedToShowFullScreenContent(AdError error){done.run();}
        });
        // Reserve time before show to prevent re-entrant requests, even if show fails.
        lastInterstitial=now;updateVisibility();
        try{ad.show(activity);}catch(RuntimeException failure){done.run();}
    }
}
