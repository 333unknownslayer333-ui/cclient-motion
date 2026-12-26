package lagoon;

import android.graphics.Canvas;
import android.view.View;
import android.view.animation.AnimationUtils;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.ui.Cells.DialogCell;

/** Once per UI process. Never change recycler child properties or touch targets. */
public final class LaunchRows {
    private static boolean played;
    private static final class LaunchCurve {
        static final float[] rest=build();
        static float[] build(){
            float[] table=new float[321];
            if(RustCore.ready){
                java.nio.ByteBuffer buf=java.nio.ByteBuffer.allocateDirect(table.length*4).order(java.nio.ByteOrder.nativeOrder());
                if(RustCore.timeline(buf,0,320)){
                    buf.asFloatBuffer().get(table);
                    for(int i=0;i<table.length;i++)table[i]=1f-table[i];
                    return table;
                }
            }
            for(int i=0;i<table.length;i++){
                float r=1f-i/320f;
                table[i]=r*r*r;
            }
            return table;
        }
    }
    private long start;
    private int firstTop, rowHeight;
    private float elapsed;
    public boolean active() { return !played || start != 0; }
    public void finish() { start=0; }
    public void frame(RecyclerView list) {
        if (!list.hasWindowFocus() || !list.isShown()) {
            finish();
            return;
        }
        long now=AnimationUtils.currentAnimationTimeMillis();
        if (start==0) {
            firstTop=Integer.MAX_VALUE;
            for (int i=0;i<list.getChildCount();i++) {
                View row=list.getChildAt(i);
                if (row instanceof DialogCell && ((DialogCell)row).getDialogId()!=0 &&
                        row.getBottom()>0 && row.getTop()<list.getHeight() && row.getHeight()>0 &&
                        row.getTop()<firstTop) {
                    firstTop=row.getTop();
                    rowHeight=row.getHeight();
                }
            }
            if (firstTop==Integer.MAX_VALUE) return;
            played=true;
            start=now;
        }
        elapsed=now-start;
        if (elapsed>=504 || Zoom.userLight || !Motion.enabled() || list.getScrollState()!=0) {
            finish();
            return;
        }
        list.postInvalidateOnAnimation();
    }

    public int apply(Canvas canvas, View row) {
        if (start==0) return 0;
        float index=Math.min(8f,Math.max(0f,(row.getTop()-firstTop)/(float)rowHeight));
        int ms=Math.max(0,Math.round(elapsed-index*23f));
        if(ms>=320)return 0;
        float rest=LaunchCurve.rest[ms];
        int save=canvas.save();
        canvas.translate(0,rowHeight*.30f*rest);
        float scale=1f-.045f*rest;
        canvas.scale(scale,scale,row.getLeft()+row.getWidth()*.5f,row.getTop()+row.getHeight()*.5f);
        return save;
    }
}
