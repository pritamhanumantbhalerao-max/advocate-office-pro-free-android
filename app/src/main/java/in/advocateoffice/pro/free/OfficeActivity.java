package in.advocateoffice.pro.free;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.*;
import android.widget.*;

public final class OfficeActivity extends Activity {
    private static final String HOST="advocate-office-public-free.onrender.com";
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private boolean failed;
    private LinearLayout root;
    private TextView message;
    private Button retry;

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
        setContentView(root);root.requestApplyInsets();
        web=new WebView(this);web.setBackgroundColor(0xff0b192b);
        web.setContentDescription("Office sign in and workspace");
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        message=new TextView(this);message.setTextColor(0xffffffff);message.setGravity(android.view.Gravity.CENTER);
        message.setText("Could not load the office. Check your internet connection.");
        root.addView(message,new LinearLayout.LayoutParams(-1,-2));message.setVisibility(View.GONE);
        retry=new Button(this);retry.setText("Retry sign in");root.addView(retry);retry.setVisibility(View.GONE);
        retry.setOnClickListener(v->{ failed=false;message.setVisibility(View.GONE);retry.setVisibility(View.GONE);web.loadUrl(getString(R.string.launch_url)); });
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> callback,FileChooserParams params) {
                if(fileCallback!=null)fileCallback.onReceiveValue(null);
                fileCallback=callback;
                try { startActivityForResult(params.createIntent(), 4401); return true; }
                catch(android.content.ActivityNotFoundException e){fileCallback.onReceiveValue(null);fileCallback=null;return true;}
            }
        });
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
                if(!request.isForMainFrame())return false;
                Uri uri=request.getUrl();if(firstParty(uri))return false;external(uri);return true;
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError err){
                if(req.isForMainFrame()){failed=true;message.setVisibility(View.VISIBLE);retry.setVisibility(View.VISIBLE);}
            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError err) {
                h.cancel();failed=true;message.setVisibility(View.VISIBLE);retry.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView v,String u){
                if(!failed){message.setVisibility(View.GONE);retry.setVisibility(View.GONE);}
            }
        });
        web.setDownloadListener((url,ua,disposition,mime,length)->{
            Uri uri=Uri.parse(url);
            if("https".equalsIgnoreCase(uri.getScheme()))external(uri);
            else Toast.makeText(this,"For this download, use the office website in your browser.",Toast.LENGTH_LONG).show();
        });
        if(android.os.Build.VERSION.SDK_INT>=33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                () -> { if(web!=null && web.canGoBack())web.goBack();else finish(); });
        }
        web.loadUrl(getString(R.string.launch_url));
        android.util.Log.i("AOPOffice","Direct office login route: "+getString(R.string.launch_url));
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==4401 && fileCallback!=null){fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,data));fileCallback=null;}
    }
    @Override protected void onDestroy(){if(fileCallback!=null)fileCallback.onReceiveValue(null);if(web!=null){root.removeView(web);web.destroy();}super.onDestroy();}
}
