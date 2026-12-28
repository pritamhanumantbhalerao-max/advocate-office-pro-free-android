package in.advocateoffice.pro.free;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.util.Base64;
import android.webkit.WebView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.util.function.BooleanSupplier;

final class DocumentPdfShare {
    static final int SAVE_PDF=4420;
    private static final int LIMIT=20*1024*1024, CHUNK=60000;
    private final Activity activity;
    private final WebView web;
    private final BooleanSupplier allowed;
    private int generation;
    private File reading, pendingSave;
    private FileOutputStream stream;
    private boolean transferring;
    DocumentPdfShare(Activity a,WebView w,BooleanSupplier guard){
        activity=a;web=w;allowed=guard;
        File dir=new File(a.getCacheDir(),"document-share");
        File[] files=dir.listFiles();
        if(files!=null)for(File f:files)if(System.currentTimeMillis()-f.lastModified()>3600000L){File[] children=f.listFiles();if(children!=null)for(File child:children)child.delete();f.delete();}
    }
    boolean command(Uri uri,boolean gesture){
        if(!"advpro".equals(uri.getScheme())||!"document-pdf".equals(uri.getHost()))return false;
        String path=uri.getPath();
        if(!gesture||!allowed.getAsBoolean()||uri.getQuery()!=null||uri.getFragment()!=null||uri.getPort()!=-1||uri.getUserInfo()!=null||(!"/whatsapp".equals(path)&&!"/share".equals(path)&&!"/save".equals(path)))return true;
        if(transferring||pendingSave!=null)return true;
        int job=++generation;transferring=true;
        web.evaluateJavascript("typeof window.aopDocumentExportInfo==='function'?window.aopDocumentExportInfo():''",raw->{
            if(!valid(job))return;
            try{
                Object decoded=new JSONTokener(raw).nextValue();
                if(!(decoded instanceof String))throw new Exception();
                JSONObject info=new JSONObject((String)decoded);
                String token=info.getString("token"),name=info.getString("name");
                int count=info.getInt("size"),length=info.getInt("length");
                if(!token.matches("[a-zA-Z0-9-]{1,80}")||name.length()>110||!name.endsWith(".pdf")||name.contains("/")||name.contains("\\")||count<5||count>LIMIT||length!=4*((count+2)/3))throw new Exception();
                File dir=new File(activity.getCacheDir(),"document-share");
                if(!dir.exists()&&!dir.mkdirs())throw new Exception();
                File session=new File(dir,java.util.UUID.randomUUID().toString());
                if(!session.mkdirs())throw new Exception();
                reading=new File(session,name);stream=new FileOutputStream(reading);
                read(job,token,name,count,length,0,path);
            }catch(Exception e){fail();}
        });return true;
    }
    private boolean valid(int job){return job==generation&&transferring&&allowed.getAsBoolean()&&!activity.isFinishing()&&!activity.isDestroyed();}
    private void read(int job,String token,String name,int bytes,int length,int offset,String path){
        if(!valid(job))return;
        int size=Math.min(CHUNK,length-offset);
        web.evaluateJavascript("window.aopDocumentExportChunk("+JSONObject.quote(token)+","+offset+","+size+")",raw->{
            if(!valid(job))return;
            try{
                Object response=new JSONTokener(raw).nextValue();
                if(!(response instanceof String))throw new Exception();
                String b64=(String)response;
                if(b64.length()!=size)throw new Exception();
                byte[] decoded=Base64.decode(b64,Base64.NO_WRAP);
                if(offset==0&&(decoded.length<5||decoded[0]!='%'||decoded[1]!='P'||decoded[2]!='D'||decoded[3]!='F'||decoded[4]!='-'))throw new Exception();
                stream.write(decoded);
                if(offset+size<length){read(job,token,name,bytes,length,offset+size,path);return;}
                stream.close();stream=null;
                if(reading.length()!=bytes)throw new Exception();
                File file=reading;reading=null;transferring=false;
                if(!"/save".equals(path)){
                    Uri content=FileProvider.getUriForFile(activity,activity.getPackageName()+".documentfiles",file);
                    Intent send=new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,content);
                    send.setClipData(ClipData.newRawUri("PDF",content));send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if("/whatsapp".equals(path)){
                        // Keep the recipient and final confirmation in WhatsApp.
                        for(String target:new String[]{"com.whatsapp","com.whatsapp.w4b"}){
                            try{
                                activity.startActivity(new Intent(send).setPackage(target));
                                return;
                            }catch(android.content.ActivityNotFoundException | SecurityException unavailable){
                                // Try the other client, then the system chooser.
                            }
                        }
                    }
                    activity.startActivity(Intent.createChooser(send,"Share PDF with WhatsApp or another app"));
                }else{
                    pendingSave=file;
                    Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf").putExtra(Intent.EXTRA_TITLE,name);
                    activity.startActivityForResult(save,SAVE_PDF);
                }
            }catch(Exception e){if(pendingSave!=null){remove(pendingSave);pendingSave=null;}fail();}
        });
    }
    void result(int code,Intent data){
        File file=pendingSave;pendingSave=null;if(file==null)return;
        try{
            if(code==Activity.RESULT_OK&&data!=null&&data.getData()!=null){
                try(FileInputStream in=new FileInputStream(file);OutputStream out=activity.getContentResolver().openOutputStream(data.getData())){
                    if(out==null)throw new Exception();byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                }
                Toast.makeText(activity,"PDF saved.",Toast.LENGTH_SHORT).show();
            }
        }catch(Exception e){Toast.makeText(activity,"Could not save PDF.",Toast.LENGTH_LONG).show();}
        finally{remove(file);}
    }
    private void remove(File f){if(f!=null){f.delete();File parent=f.getParentFile();if(parent!=null)parent.delete();}}
    void invalidate(){generation++;transferring=false;if(stream!=null)try{stream.close();}catch(Exception ignored){}stream=null;remove(reading);reading=null;}
    private void fail(){invalidate();Toast.makeText(activity,"PDF could not be transferred. Create it again and retry.",Toast.LENGTH_LONG).show();}
    void destroy(){invalidate();remove(pendingSave);pendingSave=null;}
}
