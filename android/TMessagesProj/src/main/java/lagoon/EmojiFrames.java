package lagoon;

import android.graphics.Rect;
import android.os.Looper;
import android.view.View;
import java.util.WeakHashMap;

/** Several spans can request the same hardware display list in one traversal. */
public final class EmojiFrames {
    private static final WeakHashMap<View,Stamp> stamps=new WeakHashMap<>();
    private static final class Stamp { long time=-1; }
    public static void invalidate(View view){invalidate(view,null);}
    public static void invalidate(View view,Rect bounds){
        if(Looper.myLooper()==Looper.getMainLooper() && view.isHardwareAccelerated()
                && view.isAttachedToWindow() && view.getVisibility()==View.VISIBLE){
            long now=view.getDrawingTime();
            if(now>0){
                Stamp stamp=stamps.get(view);
                if(stamp==null)stamps.put(view,stamp=new Stamp());
                if(stamp.time==now && view.isDirty())return;
                // Hardware rendering on API 24+ redraws the display list for the
                // entire view. Preserve custom invalidation callbacks on the first hit.
                stamp.time=now;
            }
        }
        if(bounds==null)view.invalidate();else view.invalidate(bounds);
    }
}
