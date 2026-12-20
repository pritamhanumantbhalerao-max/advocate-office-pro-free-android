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

/** Native advertising surface, separate from the authenticated office. */
public final class WelcomeActivity extends Activity {
    private boolean leaving;
    private NativeAds ads;
    private int chapter;
    private TextView chapterHeading, chapterCopy, position;
    private Button previous, next;
    private ScrollView guideScroll;
    private static final String[][] TOPICS={
        {"Review the court diary","Check the hearings saved for today and the upcoming week. Verify the actual date with the official court portal or registry; a saved date may be stale. Keep the next preparation task brief, note documents and instructions to obtain, and update the record after each hearing. Reserve preparation time ahead of the listed date."},
        {"Track fees clearly","Keep the invoice reference, agreed work, total charge and actual collection consistent. For example, a fictional bill of ₹10,000 with ₹4,000 received has ₹6,000 outstanding. Review the amount and due date before sharing a payment reminder. Reconcile recorded receipts with actual transactions."},
        {"Reconcile the office wallet","Record money only on its actual transaction date. Separate Cash, Bank and UPI entries. Closing recorded funds equal opening funds plus receipts minus expenses. Compare totals with the appropriate records and avoid duplicating invoice payments. Review corrections and keep a reliable backup."},
        {"Protect the office records","Use invented data during testing, export regular backups and keep the files in access-controlled storage. Sign out on shared devices. Never share your OTP or confidential case details with an advertiser. Verify the recipient before sending documents or fee reminders."}
    };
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
        final boolean guide = getIntent().getBooleanExtra("showGuide", false);
        // Launch the existing first-party OTP screen directly. No native credential collection.
        if (!guide) {
            if (android.os.Build.VERSION.SDK_INT >= 25) {
                try {
                    android.content.pm.ShortcutManager manager=getSystemService(android.content.pm.ShortcutManager.class);
                    if(manager!=null) {
                        Intent guideIntent=new Intent(this,WelcomeActivity.class)
                            .setAction(Intent.ACTION_VIEW).putExtra("showGuide",true);
                        android.content.pm.ShortcutInfo shortcut=new android.content.pm.ShortcutInfo.Builder(this,"practice-guide")
                            .setShortLabel("Practice guide").setLongLabel("Practice guide / कार्यालय मार्गदर्शक")
                            .setIcon(android.graphics.drawable.Icon.createWithResource(this,R.drawable.office_mark))
                            .setIntent(guideIntent).build();
                        new Thread(() -> {
                            try { manager.addDynamicShortcuts(java.util.Collections.singletonList(shortcut)); }
                            catch (RuntimeException ignored) { /* Optional launcher shortcut. */ }
                        }, "aop-shortcut").start();
                    }
                } catch(RuntimeException ignored) { /* Optional launcher shortcut. */ }
            }
            try {
                startActivity(new Intent(this,OfficeActivity.class));
                leaving=true;
                finish();
                return;
            } catch(android.content.ActivityNotFoundException ignored) {
                // Retain the existing recovery screen if the trusted launcher is unavailable.
            }
        }
        ScrollView scroll=new ScrollView(this);
        scroll.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{NAVY,0xff203B55,NAVY})); scroll.setFillViewport(true);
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

        if (!guide) {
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
                startActivity(new Intent(this,OfficeActivity.class));
                leaving=true;finish();
            } catch(android.content.ActivityNotFoundException e) {
                android.widget.Toast.makeText(this,"Unable to open the office. Please try again.",android.widget.Toast.LENGTH_LONG).show();
            }
        });
        Button guideButton=action("Practice guide / कार्यालय मार्गदर्शक",false);add(card,guideButton,10);
        guideButton.setOnClickListener(v -> startActivity(new Intent(this,WelcomeActivity.class).putExtra("showGuide",true)));
        Button info=action("Privacy information",false);add(card,info,10);
        info.setOnClickListener(v -> {
            try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://advocate-office-public-free.onrender.com/privacy.html")));}
            catch (android.content.ActivityNotFoundException e) {android.widget.Toast.makeText(this,"Open the website to review privacy information.",android.widget.Toast.LENGTH_LONG).show();}
        });
        TextView foot=label("Free edition",12,MUTED);add(page,foot,16);
        } else {
            Button back=action("‹ Back to office home",false);add(page,back,0);
            back.setOnClickListener(v -> finish());
            TextView title=label("Daily practice guide",26,WHITE);add(page,title,20);
            position=label("",12,GOLD);add(page,position,12);
            LinearLayout guideCard=new LinearLayout(this);guideCard.setOrientation(LinearLayout.VERTICAL);
            guideCard.setBackground(shape(PANEL,16,BORDER));guideCard.setPadding(dp(16),dp(20),dp(16),dp(20));add(page,guideCard,14);
            chapterHeading=label("",21,WHITE);chapterHeading.setGravity(Gravity.START);add(guideCard,chapterHeading,0);
            chapterCopy=label("",16,MUTED);chapterCopy.setGravity(Gravity.START);chapterCopy.setLineSpacing(dp(5),1);add(guideCard,chapterCopy,12);
            previous=action("Previous guide",false);add(page,previous,18);
            next=action("Next guide",true);add(page,next,10);
            previous.setOnClickListener(v->{if(chapter>0){chapter--;renderChapter();}});
            next.setOnClickListener(v->{
                if(chapter>=TOPICS.length-1)return;
                Runnable proceed=()->{chapter++;renderChapter();};
                if(ads!=null)ads.nextChapter(proceed);else proceed.run();
            });
            Button allGuides=action("More practice guides",false);add(page,allGuides,16);
            allGuides.setOnClickListener(v -> {
                try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://advocate-office-practice-guides.onrender.com/")));}
                catch(android.content.ActivityNotFoundException e){android.widget.Toast.makeText(this,"Open the website to read more guides.",android.widget.Toast.LENGTH_LONG).show();}
            });
            guideScroll=scroll;
            renderChapter();
        }
        // Install the decor before accessing its WindowInsetsController.
        // On Android 16 PhoneWindow.getInsetsController() can throw if decor is not created.
        if(guide){
            LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(NAVY);
            root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            ads=new NativeAds(this,root,true);
            setContentView(root);
            configureBars(scroll);
            // Apply system insets once to the entire layout, including the native banner.
            scroll.setOnApplyWindowInsetsListener(null);
            root.setOnApplyWindowInsetsListener((v,i)->{
                if(android.os.Build.VERSION.SDK_INT>=30){
                    android.graphics.Insets in=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
                    v.setPadding(in.left,in.top,in.right,in.bottom);
                }else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
                return i;
            });
            root.requestApplyInsets();
            ads.setEligible(true);
        }else{
            setContentView(scroll);configureBars(scroll);scroll.requestApplyInsets();
        }
    }
    private void renderChapter(){
        position.setText("Guide "+(chapter+1)+" of "+TOPICS.length);
        chapterHeading.setText(TOPICS[chapter][0]);chapterCopy.setText(TOPICS[chapter][1]);
        if(android.os.Build.VERSION.SDK_INT>=26 && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            for(TextView view:new TextView[]{chapterHeading,chapterCopy}) {
                view.animate().cancel();view.setAlpha(0.65f);view.setTranslationY(dp(5));
                view.animate().alpha(1f).translationY(0f).setDuration(220).start();
            }
        }
        previous.setVisibility(chapter==0?View.GONE:View.VISIBLE);
        next.setVisibility(chapter==TOPICS.length-1?View.GONE:View.VISIBLE);
        if(guideScroll!=null)guideScroll.post(()->guideScroll.smoothScrollTo(0,0));
        if(ads!=null)ads.setEligible(true);
    }
    @Override protected void onPause(){if(ads!=null)ads.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(ads!=null)ads.resume();}
    @Override protected void onDestroy(){leaving=true;if(ads!=null)ads.destroy();super.onDestroy();}
}
