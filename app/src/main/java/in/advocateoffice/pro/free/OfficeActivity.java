package in.advocateoffice.pro.free;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.MotionEvent;
import android.webkit.*;
import android.widget.*;

public final class OfficeActivity extends ComponentActivity {
    private static final String HOST="advocate-office-public-free.onrender.com";
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private boolean failed;
    private LinearLayout root;
    private TextView message;
    private Button retry, guides, refreshButton;
    private ProgressBar refreshProgress;
    private boolean refreshInFlight, refreshDialogOpen, pullTracking;
    private float pullX,pullY;
    private static final String REFRESH_CHECK =
        "(function(){try{if(location.pathname==='/login.html')return !Array.from(document.querySelectorAll('[aria-busy=true],button:disabled')).some(e=>e.getClientRects().length>0);" +
        "if(location.pathname!='/office.html'||window.aopOfficeReady!==true||document.body.classList.contains('locked'))return false;" +
        "var sync=document.getElementById('smartSync');if(!sync||!['loaded','saved'].includes(sync.dataset.state))return false;" +
        "if(document.querySelector('dialog[open],[aria-modal=true],#cashEditOverlay:not([hidden])'))return false;" +
        "return !!document.querySelector('#dashboard.page:not(.hidden),#caseList.page:not(.hidden),#invoices.page:not(.hidden),#clients.page:not(.hidden)');}catch(e){return false;}})()";
    private CourtExportLink courtExport;
    private DocumentPdfShare documentPdf;
    private ReminderBridge reminders;
    private Uri cameraOutput;
    private OfficeSplash splash;
    private boolean resumed, pageReady, checking, backInFlight;
    private int navigationEpoch;
    private final Handler handler=new Handler(Looper.getMainLooper());
    // Only a boolean is returned from the first-party page.
    private static final String GUIDE_ELIGIBILITY =
        "(function(){try{if(location.pathname!='/office.html'||!document.body||document.body.classList.contains('locked'))return false;" +
        "var f=document.activeElement;if(f&&f.matches('input,textarea,select,[contenteditable=true]'))return false;" +
        "var modal=document.querySelector('#cashEditOverlay:not([hidden]),#invoicePreview:not(.hidden),dialog[open],[aria-modal=true]');if(modal)return false;" +
        "if(document.getElementById('mobileMenu')&&!document.getElementById('mobileMenu').hidden)return false;" +
        "return !!document.querySelector('#dashboard.page:not(.hidden),#invoices.page:not(.hidden),#caseList.page:not(.hidden),#wallet.page:not(.hidden),#officeTools.page:not(.hidden),#clients.page:not(.hidden)');}catch(e){return false;}})()";
    private final Runnable checkOfficeState=new Runnable(){@Override public void run(){
        if(!resumed||isFinishing()||isDestroyed())return;
        updateGuideVisibility();
        if(reminders!=null)reminders.refresh();
        handler.postDelayed(this,850);
    }};
    private void updateGuideVisibility(){
        if(web==null||!resumed||!pageReady||failed||(splash!=null&&splash.showing())||web.getUrl()==null) {hideGuides();return;}
        Uri uri=Uri.parse(web.getUrl());
        if(!firstParty(uri)||!"/office.html".equals(uri.getPath())){hideGuides();return;}
        if(android.os.Build.VERSION.SDK_INT>=30 && root.getRootWindowInsets()!=null &&
            root.getRootWindowInsets().isVisible(android.view.WindowInsets.Type.ime())){hideGuides();return;}
        if(checking)return;
        checking=true;final int epoch=navigationEpoch;
        web.evaluateJavascript(GUIDE_ELIGIBILITY,value->{
            checking=false;
            if(epoch!=navigationEpoch||!resumed||!pageReady||failed||isFinishing()||isDestroyed())return;
            boolean eligible="true".equals(value);
            guides.setVisibility(eligible?View.VISIBLE:View.GONE);
        });
    }
    private void hideGuides(){
        if(guides!=null)guides.setVisibility(View.GONE);
    }

    private static boolean firstParty(Uri uri) {
        return "https".equalsIgnoreCase(uri.getScheme()) && HOST.equalsIgnoreCase(uri.getHost())
            && (uri.getPort()==-1 || uri.getPort()==443);
    }
    private void external(Uri uri) {
        if(!"https".equalsIgnoreCase(uri.getScheme()) && !"tel".equalsIgnoreCase(uri.getScheme())
                && !"mailto".equalsIgnoreCase(uri.getScheme()) && !"whatsapp".equalsIgnoreCase(uri.getScheme())) return;
        try { startActivity(new Intent(Intent.ACTION_VIEW,uri)); }
        catch(android.content.ActivityNotFoundException e) { Toast.makeText(this,"No app available to open this link.",Toast.LENGTH_SHORT).show(); }
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff0b192b);
        root.setOnApplyWindowInsetsListener((v,i)->{
            if(android.os.Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets in=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
                v.setPadding(in.left,in.top,in.right,in.bottom);
            } else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        FrameLayout shell=new FrameLayout(this);shell.setBackgroundColor(0xff0b192b);shell.addView(root,new FrameLayout.LayoutParams(-1,-1));
        setContentView(shell);root.requestApplyInsets();
        web=new WebView(this);web.setBackgroundColor(0xff0b192b);
        web.setContentDescription("Office sign in and workspace");
        LinearLayout refreshBar=new LinearLayout(this);refreshBar.setOrientation(LinearLayout.HORIZONTAL);
        refreshBar.setGravity(android.view.Gravity.END|android.view.Gravity.CENTER_VERTICAL);
        refreshBar.setBackgroundColor(0xff103f37);refreshBar.setPadding(dp(8),0,dp(8),0);
        refreshProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleSmall);
        refreshProgress.setIndeterminate(true);refreshProgress.setVisibility(View.GONE);
        refreshProgress.setContentDescription("Refreshing office");refreshBar.addView(refreshProgress,new LinearLayout.LayoutParams(dp(24),dp(24)));
        refreshButton=new Button(this);refreshButton.setText("↻ Refresh / रिफ्रेश");refreshButton.setAllCaps(false);
        refreshButton.setTextColor(0xffd7f4e1);refreshButton.setTextSize(13);refreshButton.setMinHeight(dp(44));
        refreshButton.setBackgroundColor(0x00000000);refreshButton.setEnabled(false);
        refreshButton.setContentDescription("Refresh office");refreshBar.addView(refreshButton,new LinearLayout.LayoutParams(-2,dp(44)));
        root.addView(refreshBar,new LinearLayout.LayoutParams(-1,dp(44)));
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        refreshButton.setOnClickListener(v->requestRefresh());
        web.setOnTouchListener((v,event)->trackRefreshPull(event));
        message=new TextView(this);message.setTextColor(0xffffffff);message.setGravity(android.view.Gravity.CENTER);
        message.setText("Could not load the office. Check your internet connection.");
        root.addView(message,new LinearLayout.LayoutParams(-1,-2));message.setVisibility(View.GONE);
        retry=new Button(this);retry.setText("Retry sign in");root.addView(retry);retry.setVisibility(View.GONE);
        retry.setOnClickListener(v->{ failed=false;message.setVisibility(View.GONE);retry.setVisibility(View.GONE);web.loadUrl(getString(R.string.launch_url)); });
        guides=new Button(this);guides.setText("Guides / मार्गदर्शक");
        guides.setTextSize(13);guides.setAllCaps(false);guides.setVisibility(View.GONE);
        guides.setContentDescription("Practice Guides / कार्यालय मार्गदर्शक");
        guides.setBackgroundColor(0x00000000);guides.setTextColor(0xffd7f4e1);
        guides.setPadding(dp(2),0,dp(2),0);guides.setSingleLine(true);
        guides.setEllipsize(android.text.TextUtils.TruncateAt.END);
        refreshBar.addView(guides,0,new LinearLayout.LayoutParams(0,dp(44),1));
        guides.setOnClickListener(v->startActivity(new Intent(this,WelcomeActivity.class).putExtra("showGuide",true)));
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setUserAgentString(settings.getUserAgentString()+" AdvProDocumentNative/1 AdvProDailyReminder/1");
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> callback,FileChooserParams params) {
                if(fileCallback!=null)fileCallback.onReceiveValue(null);
                fileCallback=callback;
                cameraOutput=null;
                if(params.isCaptureEnabled()){
                    try{
                        java.io.File folder=new java.io.File(getCacheDir(),"document-camera");
                        if(!folder.exists())folder.mkdirs();
                        java.io.File[] oldFiles=folder.listFiles();
                        if(oldFiles!=null)for(java.io.File old:oldFiles)if(System.currentTimeMillis()-old.lastModified()>3600000L)old.delete();
                        java.io.File photo=java.io.File.createTempFile("scan-",".jpg",folder);
                        Uri output=androidx.core.content.FileProvider.getUriForFile(OfficeActivity.this,getPackageName()+".documentfiles",photo);
                        Intent capture=new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT,output);
                        capture.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        capture.setClipData(android.content.ClipData.newRawUri("Scan",output));
                        cameraOutput=output;startActivityForResult(capture,4401);return true;
                    }catch(Exception e){cameraOutput=null;}
                }
                try { startActivityForResult(params.createIntent(), 4401); return true; }
                catch(android.content.ActivityNotFoundException e){fileCallback.onReceiveValue(null);fileCallback=null;return true;}
            }
        });
        courtExport=new CourtExportLink(this,web,()->{
            if(!resumed||!pageReady||failed||web==null||web.getUrl()==null)return false;
            Uri current=Uri.parse(web.getUrl());return firstParty(current)&&"/office.html".equals(current.getPath());
        });
        documentPdf=new DocumentPdfShare(this,web,()->{
            if(!resumed||!pageReady||failed||web==null||web.getUrl()==null)return false;
            Uri current=Uri.parse(web.getUrl());return firstParty(current)&&"/office.html".equals(current.getPath());
        });
        reminders=new ReminderBridge(this,web,()->{
            if(!resumed||!pageReady||failed||web==null||web.getUrl()==null)return false;
            Uri current=Uri.parse(web.getUrl());return firstParty(current)&&"/office.html".equals(current.getPath());
        },getIntent().getBooleanExtra(NativeReminders.OPEN,false));
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
                if(!request.isForMainFrame())return false;
                Uri uri=request.getUrl();if(reminders!=null&&reminders.command(uri,request.hasGesture()))return true;if(documentPdf!=null&&documentPdf.command(uri,request.hasGesture()))return true;if(courtExport!=null&&courtExport.command(uri,request.hasGesture()))return true;if(firstParty(uri))return false;external(uri);return true;
            }
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){
                pageReady=false;navigationEpoch++;checking=false;backInFlight=false;refreshInFlight=false;refreshButton.setEnabled(false);refreshProgress.setVisibility(View.VISIBLE);hideGuides();if(reminders!=null)reminders.pageStarted(url);if(courtExport!=null)courtExport.invalidate();if(documentPdf!=null)documentPdf.invalidate();
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError err){
                if(req.isForMainFrame()){failed=true;refreshFinished();hideGuides();if(splash!=null)splash.fail();message.setText("Could not load the office. Check your internet connection.");message.setVisibility(View.VISIBLE);retry.setVisibility(View.VISIBLE);}
            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError err) {
                h.cancel();failed=true;refreshFinished();hideGuides();if(splash!=null)splash.fail();message.setText("Secure connection unavailable. Please try again.");message.setVisibility(View.VISIBLE);retry.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView v,String u){
                if(!failed){pageReady=true;refreshFinished();message.setVisibility(View.GONE);retry.setVisibility(View.GONE);if(splash!=null)splash.finish();updateGuideVisibility();if(courtExport!=null)courtExport.resume();}
            }
        });
        web.setDownloadListener((url,ua,disposition,mime,length)->{
            Uri uri=Uri.parse(url);
            if("https".equalsIgnoreCase(uri.getScheme()))external(uri);
            else Toast.makeText(this,"For this download, use the office website in your browser.",Toast.LENGTH_LONG).show();
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed(){handleOfficeBack();}
        });
        splash=new OfficeSplash(this,shell,root,()->{
            if(!pageReady&&!failed){
                message.setText("Still loading. Check your connection or retry.");
                message.setVisibility(View.VISIBLE);retry.setVisibility(View.VISIBLE);
            }
        });
        web.loadUrl(getString(R.string.launch_url));
        android.util.Log.i("AOPOffice","Direct office login route: "+getString(R.string.launch_url));
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void refreshFinished(){
        refreshInFlight=false;refreshProgress.setVisibility(View.GONE);
        refreshButton.setEnabled(pageReady&&!failed);
    }
    private boolean trackRefreshPull(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                pullTracking=pageReady&&!failed&&!web.canScrollVertically(-1)&&e.getY()<=dp(100);
                pullX=e.getX();pullY=e.getY();break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:pullTracking=false;break;
            case MotionEvent.ACTION_MOVE:
                if(Math.abs(e.getX()-pullX)>dp(45)||e.getY()<pullY-dp(12))pullTracking=false;break;
            case MotionEvent.ACTION_UP:
                boolean trigger=pullTracking&&e.getY()-pullY>=dp(105)&&Math.abs(e.getX()-pullX)<dp(45)&&!web.canScrollVertically(-1);
                pullTracking=false;if(trigger)requestRefresh();break;
            default:break;
        }
        return false;
    }
    private boolean canRequestRefresh(){
        if(web==null||!resumed||!pageReady||failed||isFinishing()||isDestroyed()||fileCallback!=null||web.getUrl()==null)return false;
        Uri url=Uri.parse(web.getUrl());return firstParty(url)&&("/login.html".equals(url.getPath())||"/office.html".equals(url.getPath()));
    }
    private void requestRefresh(){
        if(refreshInFlight||refreshDialogOpen||!canRequestRefresh())return;
        refreshInFlight=true;final int epoch=navigationEpoch;
        web.evaluateJavascript(REFRESH_CHECK,result->{
            refreshInFlight=false;
            if(epoch!=navigationEpoch||!canRequestRefresh())return;
            if(!"true".equals(result)){refreshBlocked();return;}
            refreshDialogOpen=true;
            new android.app.AlertDialog.Builder(this).setTitle("Refresh office / रिफ्रेश")
                .setMessage("Saved data will remain. Unsaved changes may be lost. Refresh now? / न जतन केलेले बदल नष्ट होऊ शकतात.")
                .setNegativeButton("Cancel",null).setPositiveButton("Refresh",(d,w)->confirmRefresh(epoch))
                .setOnDismissListener(d->refreshDialogOpen=false).show();
        });
    }
    private void refreshBlocked(){
        Toast.makeText(this,"Finish saving or close the editor, then return to the dashboard and refresh. / पहिले काम जतन करा.",Toast.LENGTH_LONG).show();
    }
    private void confirmRefresh(int epoch){
        if(epoch!=navigationEpoch||!canRequestRefresh()||refreshInFlight)return;
        refreshInFlight=true;
        web.evaluateJavascript(REFRESH_CHECK,result->{
            refreshInFlight=false;
            if(epoch!=navigationEpoch||!canRequestRefresh())return;
            if(!"true".equals(result)){refreshBlocked();return;}
            refreshButton.setEnabled(false);refreshProgress.setVisibility(View.VISIBLE);hideGuides();web.reload();
            android.util.Log.i("AOPOffice","User-confirmed office refresh");
        });
    }
    // First dismiss the first-party office's sheet, editor, menu or previous in-page
    // route. The boolean response contains no office records or credentials.
    private void handleOfficeBack(){
        if(isFinishing()||isDestroyed()||backInFlight)return;
        if(web==null){finish();return;}
        String current=web.getUrl();
        Uri uri=current==null?null:Uri.parse(current);
        if(!failed&&pageReady&&uri!=null&&firstParty(uri)&&"/office.html".equals(uri.getPath())){
            backInFlight=true;
            final int epoch=navigationEpoch;
            web.evaluateJavascript("(function(){try{return typeof window.aopOfficeBack==='function'?window.aopOfficeBack():null}catch(e){return null}})()",value->{
                backInFlight=false;
                if(isFinishing()||isDestroyed()||epoch!=navigationEpoch)return;
                if("true".equals(value))return;
                if("false".equals(value)){
                    new android.app.AlertDialog.Builder(this).setTitle("Close office?")
                        .setMessage("Saved records stay in your account. Finish saving any open work before closing.")
                        .setNegativeButton("Stay",null).setPositiveButton("Close",(d,w)->finish()).show();
                }else if(web.canGoBack())web.goBack();else finish();
            });
            return;
        }
        if(web.canGoBack())web.goBack();else finish();
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==CourtExportLink.PICK_DOCUMENT && courtExport!=null){courtExport.result(result,data);return;}
        if(request==DocumentPdfShare.SAVE_PDF&&documentPdf!=null){documentPdf.result(result,data);return;}
        if(request==4401 && fileCallback!=null){
            Uri[] chosen=cameraOutput!=null?(result==RESULT_OK?new Uri[]{cameraOutput}:null):WebChromeClient.FileChooserParams.parseResult(result,data);
            fileCallback.onReceiveValue(chosen);fileCallback=null;cameraOutput=null;
        }
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(reminders!=null&&intent.getBooleanExtra(NativeReminders.OPEN,false))reminders.open();}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(reminders!=null)reminders.permissionResult(request,results);}
    @Override protected void onResume(){
        super.onResume();resumed=true;if(web!=null)web.onResume();
        handler.removeCallbacks(checkOfficeState);handler.post(checkOfficeState);if(courtExport!=null)courtExport.resume();
    }
    @Override protected void onPause(){
        resumed=false;navigationEpoch++;refreshInFlight=false;pullTracking=false;checking=false;handler.removeCallbacks(checkOfficeState);hideGuides();if(reminders!=null)reminders.paused();if(courtExport!=null)courtExport.invalidate();if(documentPdf!=null)documentPdf.invalidate();
        if(web!=null)web.onPause();super.onPause();
    }
    @Override protected void onDestroy(){handler.removeCallbacks(checkOfficeState);if(reminders!=null)reminders.destroy();if(courtExport!=null)courtExport.destroy();if(documentPdf!=null)documentPdf.destroy();if(splash!=null)splash.destroy();if(fileCallback!=null)fileCallback.onReceiveValue(null);if(web!=null){root.removeView(web);web.destroy();}super.onDestroy();}
}


