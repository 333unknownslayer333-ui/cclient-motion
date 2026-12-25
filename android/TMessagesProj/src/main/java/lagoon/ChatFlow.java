package lagoon;

import android.graphics.Canvas;
import android.view.View;
import android.view.animation.AnimationUtils;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Owned by one RecyclerView. No retained rows or global map on drawChild. */
public final class ChatFlow {
    private static long busyUntil;
    static boolean moving(long now){return now<busyUntil;}
    static boolean moving(){return moving(android.os.SystemClock.uptimeMillis());}
    public static void activity(int dy){
        if(dy!=0) busyUntil=android.os.SystemClock.uptimeMillis()+145;
    }
    public static int glassInterval(){
        if(!moving())return 0;
        return Zoom.pressure>=2?65:Zoom.pressure>0||DeviceBudget.tier==DeviceBudget.LOW?40:0;
    }
    private boolean scrolling, flinging, scale, batch, prepared;
    private int delta, height, count, dt;
    private long last;
    private float wave, speed, top, invRange;
    private ByteBuffer rows;
    private boolean nativeRows=RustCore.ready;

    public void state(View list,int state) {
        if(state==0) {
            scrolling=flinging=false;
            delta=0;
            if(wave!=0)list.postInvalidateOnAnimation();
        } else if(state==1) {
            scrolling=!Zoom.userLight && Motion.enabled();
            flinging=false;
            last=AnimationUtils.currentAnimationTimeMillis()-12;
            delta=0;
            if(!scrolling)wave=0;
        } else flinging=scrolling && state==2;
    }
    public void scroll(int dy) {
        activity(dy);
        if(scrolling)delta+=dy;
    }
    public void detach(){
        scrolling=flinging=batch=prepared=false;
        delta=count=0;
        wave=0;
    }
    // Time-based damping gives the same response on 60, 90 and 120 Hz panels.
    static float advance(float wave,float speed,long dt) {
        if(RustCore.ready && dt>=0 && dt<=140)return RustCore.wave(wave,speed,(int)dt);
        float x=Math.max(0,Math.abs(speed)-0.105f);
        float target=Math.copySign(Math.min(1f,x/(x+.675f)*1.24f),speed);
        double tau=target*wave<0 ? 19 : Math.abs(target)>Math.abs(wave) ? 26 : 42;
        if(target==0 && wave==0)return 0;
        float next=target+(wave-target)*(float)Math.exp(-dt/tau);
        return Math.abs(next)<0.012f ? 0f : next;
    }
    public boolean begin(View list) {
        prepared=batch=false;
        count=0;
        if(delta==0 && wave==0)return false;
        long now=AnimationUtils.currentAnimationTimeMillis();
        long elapsed=now-last;
        if(elapsed<0||elapsed>140||Zoom.userLight||!Motion.enabled()){
            wave=0; delta=0; last=now;
            return false;
        }
        // Multiple draws of the list in one vsync must not integrate twice.
        dt=(int)elapsed;
        speed=delta/(Math.max(4,dt)*list.getResources().getDisplayMetrics().density);
        if(dt>0){delta=0;last=now;}
        top=list.getPaddingTop();
        height=list.getHeight();
        invRange=1f/Math.max(1,height-top-list.getPaddingBottom());
        scale=Zoom.pressure==0 && dt<=24;
        prepared=true;
        if(nativeRows && rows==null)rows=ByteBuffer.allocateDirect(128*8).order(ByteOrder.nativeOrder());
        return nativeRows;
    }
    public int row(View v) {
        if(count>=128 || v.getBottom()<=0 || v.getTop()>=height)return -1;
        int offset=count++*8;
        rows.putFloat(offset,v.getTop());
        rows.putFloat(offset+4,v.getHeight());
        return offset;
    }
    public void finish(View list) {
        if(!prepared)return;
        if(count>0 && nativeRows){
            try{
                float next=RustCore.scrollRows(rows,count,wave,speed,dt,top,invRange,scale);
                if(next>=-1 && next<=1){wave=next;batch=true;}
                else nativeRows=false;
            }catch(LinkageError missing){nativeRows=false;}
        }
        if(!batch && dt>0)wave=advance(wave,speed,dt);
        if(wave!=0 && !flinging)list.postInvalidateOnAnimation();
    }
    public int transform(Canvas canvas,View row,int slot) {
        if(wave==0 || !prepared || row.getTranslationX()!=0 || row.getTranslationY()!=0)return 0;
        float dy,shrink;
        if(batch){
            if(slot<0 || slot>=count*8)return 0;
            dy=rows.getFloat(slot);
            if(dy==0)return 0;
            shrink=rows.getFloat(slot+4);
        }else{
            int h=row.getHeight();
            if(row.getBottom()<=0 || row.getTop()>=height || h<=0)return 0;
            float pos=Math.max(0,Math.min(1,(row.getTop()+h*.5f-top)*invRange));
            float incoming=wave>0?pos:1-pos;
            float amount=wave*(.04f+.96f*incoming*incoming*(3-2*incoming));
            dy=amount*h*.425f;
            if(Math.abs(dy)<1f)return 0;
            shrink=scale?Math.abs(amount)*incoming:0;
        }
        int n=canvas.save();
        canvas.translate(0,dy);
        if(shrink>.095f)canvas.scale(1-.051f*shrink,1-.060f*shrink,
                row.getLeft()+row.getWidth()*.5f,row.getTop()+row.getHeight()*.5f);
        return n;
    }
}
