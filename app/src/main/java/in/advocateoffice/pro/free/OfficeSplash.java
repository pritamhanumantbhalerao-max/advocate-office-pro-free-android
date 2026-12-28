package in.advocateoffice.pro.free;

import android.app.Activity;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import androidx.core.graphics.PathParser;

/** The sign-in WebView loads behind one native launch overlay. */
final class OfficeSplash {
    private static final long INTRO_MS=1900;
    private final FrameLayout shell, overlay;
    private final View office;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final boolean animated;
    private final CourtArt art;
    private boolean dismissing,finished;
    private long started;
    private final Runnable timeout;

    OfficeSplash(Activity activity,FrameLayout shell,View office,Runnable onSlowLoad) {
        this.shell=shell;this.office=office;
        animated=Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled();
        overlay=new FrameLayout(activity);
        overlay.setBackgroundColor(0xff03152b);
        overlay.setClickable(true);
        office.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        overlay.setOnApplyWindowInsetsListener((v,i)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        art=new CourtArt(activity,animated);
        overlay.addView(art,new FrameLayout.LayoutParams(-1,-1));
        shell.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
        overlay.requestApplyInsets();
        timeout=()->{
            if(finished||dismissing)return;
            onSlowLoad.run();
            dismiss(false);
        };
        handler.postDelayed(timeout,7000);
    }
    boolean showing(){return !finished;}
    void finish(){
        if(finished||dismissing)return;
        handler.removeCallbacks(timeout);
        long elapsed=started==0?0:SystemClock.elapsedRealtime()-started;
        handler.postDelayed(()->dismiss(animated),animated?Math.max(0,INTRO_MS-elapsed):0);
    }
    void fail(){dismiss(false);}
    private void dismiss(boolean fade){
        if(finished||dismissing)return;
        dismissing=true;
        handler.removeCallbacksAndMessages(null);
        if(fade)overlay.animate().alpha(0f).setDuration(190).withEndAction(this::remove).start();
        else remove();
    }
    private void remove(){
        if(finished)return;
        finished=true;
        overlay.animate().cancel();
        shell.removeView(overlay);
        office.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    void destroy(){handler.removeCallbacksAndMessages(null);remove();}

    /** Golden courthouse in the same 260-unit coordinate system as the office intro. */
    private final class CourtArt extends View {
        private static final int GOLD=0xffffdc8d;
        private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sky=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rule=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final PathMeasure measure=new PathMeasure();
        private final Path trace=new Path();
        private final Path roof=path("M18 64L130 14L242 64Z M32 59L130 23L228 59Z M20 68H240V75H20Z M130 38V52M123 45H137");
        private final Path pillars=path("M0 80H27M4 80V139M23 80V139M0 139H27M2 84H25M2 135H25M10 88V131M17 88V131");
        private final Path steps=path("M24 144H236V150H24Z M15 154H245V160H15Z M7 164H253");
        private final Path scales=path("M130 89V131M115 131H145M108 99H152M109 99L100 116H118L109 99M151 99L142 116H160L151 99M100 116Q109 125 118 116M142 116Q151 125 160 116");
        private final int[] columns={28,69,164,205};
        private final Typeface regular=Typeface.create("serif",Typeface.NORMAL);
        private final Typeface bold=Typeface.create("serif",Typeface.BOLD);
        private final boolean motion;
        private final float unit;
        private boolean drawn;
        CourtArt(Activity context,boolean motion){
            super(context);
            this.motion=motion;
            unit=getResources().getDisplayMetrics().density;
            setContentDescription("Advocate Office PRO");
            roof.addCircle(130,45,10,Path.Direction.CW);
            scales.addCircle(130,87,3,Path.Direction.CW);
            ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
            rule.setShader(new LinearGradient(26,0,234,0,new int[]{0x00ffdc8d,GOLD,0x00ffdc8d},null,Shader.TileMode.CLAMP));
        }
        private Path path(String data){return PathParser.createPathFromPathData(data);}
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
            super.onSizeChanged(w,h,oldW,oldH);
            sky.setShader(new RadialGradient(w*.50f,h*.48f,Math.max(1f,Math.max(w,h)*.65f),
                new int[]{0xff093f65,0xff032342,0xff031329},null,Shader.TileMode.CLAMP));
        }
        private float phase(float ms,float start,float duration){
            float q=Math.max(0f,Math.min(1f,(ms-start)/duration));
            return q*(2f-q);
        }
        private void reveal(Canvas canvas,Path source,float fraction){
            if(fraction<=0)return;
            if(fraction>=1){canvas.drawPath(source,ink);return;}
            trace.rewind();measure.setPath(source,false);
            do{measure.getSegment(0,measure.getLength()*fraction,trace,true);}while(measure.nextContour());
            canvas.drawPath(trace,ink);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            long now=SystemClock.elapsedRealtime();
            if(started==0)started=now;
            float t=motion?now-started:INTRO_MS;
            int w=getWidth(),h=getHeight();
            c.drawRect(0,0,w,h,sky);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(GOLD);
            for(int i=0;i<48;i++){
                float x=((i*137+13)%487)/487f*w;
                float y=((i*79+7)%503)/503f*h-t*unit*(.002f+.0006f*(i%5));
                if(y<0)y+=h;
                ink.setAlpha((int)(78+52*Math.sin(i*1.7+t*.0019)));
                c.drawCircle(x,y,unit*(.36f+.19f*(i%6)),ink);
            }
            float scale=Math.min(Math.min(w*.61f,h*.78f),unit*320)/260f;
            c.save();c.translate(w*.5f,h*.5f);c.scale(scale,scale);c.translate(-130,-120);
            ink.setStyle(Paint.Style.STROKE);ink.setColor(GOLD);ink.setStrokeWidth(1.45f);
            reveal(c,roof,phase(t,0,820));
            for(int x:columns){
                c.save();c.translate(x,0);
                reveal(c,pillars,phase(t,240,710));c.restore();
            }
            reveal(c,steps,phase(t,410,650));
            ink.setStrokeWidth(1.85f);ink.setColor(0xffffe8ab);
            reveal(c,scales,phase(t,540,720));
            float a=phase(t,820,540);
            ink.setStyle(Paint.Style.FILL);ink.setTextSize(24);ink.setTypeface(regular);
            float left=ink.measureText("Advocate Office ");
            ink.setTypeface(bold);float x=(260-left-ink.measureText("PRO"))/2;
            float y=201+7*(1-a);
            ink.setTypeface(regular);ink.setColor(0xfff9fbff);ink.setAlpha((int)(255*a));
            c.drawText("Advocate Office ",x,y,ink);
            ink.setTypeface(bold);ink.setColor(GOLD);ink.setAlpha((int)(255*a));
            c.drawText("PRO",x+left,y,ink);
            float k=phase(t,1070,510);
            c.drawRect(130-104*k,225,130+104*k,226,rule);
            c.translate(130,225.5f);c.rotate(45);c.drawRect(-4*k,-4*k,4*k,4*k,ink);
            c.restore();
            if(!drawn&&k>=1){
                drawn=true;
                if(BuildConfig.DEBUG)android.util.Log.i("AOPOffice","Courthouse intro drawn");
            }
            if(motion&&!finished&&!dismissing)postInvalidateDelayed(30);
        }
    }
}
