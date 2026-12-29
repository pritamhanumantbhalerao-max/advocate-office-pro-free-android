package in.advocateoffice.pro.free;
import android.app.*;
import android.os.*;
import android.content.*;
import android.webkit.*;
import android.view.*;
import android.util.Log;
import java.io.*;
public class Film extends Instrumentation {
 public void onCreate(Bundle b){super.onCreate(b);start();}
 WebView find(View v){
  if(v instanceof WebView)return (WebView)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){WebView w=find(g.getChildAt(i));if(w!=null)return w;}}
  return null;
 }
 public void onStart(){
  try{
   Activity act=startActivitySync(new Intent(getTargetContext(),OfficeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   SystemClock.sleep(9500);
   runOnMainSync(()->{
    WebView w=find(act.getWindow().getDecorView());w.stopLoading();
    w.setWebChromeClient(new WebChromeClient(){public boolean onConsoleMessage(ConsoleMessage m){Log.i("OfficeFilm",m.lineNumber()+" "+m.message());return true;}});
    w.setWebViewClient(new WebViewClient(){
     public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
      String p=r.getUrl().getLastPathSegment();
      try{if(!"demo.invalid".equals(r.getUrl().getHost())||p==null||!p.matches("[a-zA-Z0-9_.-]+"))throw new IOException();
       return new WebResourceResponse(p.endsWith(".css")?"text/css":p.endsWith(".js")?"application/javascript":p.endsWith(".svg")?"image/svg+xml":"text/html","UTF-8",getContext().getAssets().open(p));}
      catch(IOException e){return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}
     }
    });
    w.loadUrl("https://demo.invalid/office.html");
   });
   SystemClock.sleep(86000);finish(0,new Bundle());
  }catch(Throwable e){Log.e("OfficeFilm","test",e);finish(1,new Bundle());}
 }
}
