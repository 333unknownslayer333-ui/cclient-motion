package lagoon;

import android.content.*;
import android.os.*;
import android.view.*;

/** UI thread only. Observe frames the app already renders, never request a heartbeat. */
final class Quality implements ViewTreeObserver.OnScrollChangedListener,Runnable {
    static java.lang.ref.WeakReference<Quality> current=new java.lang.ref.WeakReference<>(null);
    final Window window;
    final View root;
    final PowerManager power;
    final FrameBudget budget=new FrameBudget();
    int thermal;
    boolean saving,registered,posted,closed;
    long scrollUntil,lastFrame;
    Object listener;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        public void onReceive(Context context,Intent intent){
            if(!closed && power!=null){saving=power.isPowerSaveMode();schedule();}
        }
    };
    Quality(Window window){
        this.window=window; current=new java.lang.ref.WeakReference<>(this);
        root=window.getDecorView();
        Context context=root.getContext();
        power=(PowerManager)context.getSystemService(Context.POWER_SERVICE);
        root.getViewTreeObserver().addOnScrollChangedListener(this);
        if(power!=null){
            try{
                saving=power.isPowerSaveMode();
                IntentFilter filter=new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
                if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);
                else context.registerReceiver(receiver,filter);
                registered=true;
            }catch(RuntimeException ignored){}
            if(Build.VERSION.SDK_INT>=29)try{listener=Heat.listen(this);}catch(RuntimeException ignored){}
        }
        schedule();
    }
    private static final class Heat {
        static Object listen(Quality q){
            q.thermal=q.power.getCurrentThermalStatus();
            PowerManager.OnThermalStatusChangedListener l=value->{
                if(!q.closed){q.thermal=value;q.schedule();}
            };
            q.power.addThermalStatusListener(l);
            return l;
        }
        static void remove(PowerManager pm,Object l){
            pm.removeThermalStatusListener((PowerManager.OnThermalStatusChangedListener)l);
        }
    }
    public void onScrollChanged(){scrollUntil=SystemClock.uptimeMillis()+100;}
    void sample(long now,boolean moving){
        if(now<scrollUntil || moving){
            if(!root.hasWindowFocus())return;
            if(lastFrame!=0 && now-lastFrame>15000 && budget.level>0){
                budget.level=0;
                budget.resetWindow();
                schedule();
            }
            lastFrame=now;
            if(budget.frame(now))schedule();
        }
    }
    void schedule(){
        if(!closed && !posted){posted=true;root.post(this);}
    }
    public void run(){
        posted=false;
        if(closed || !root.isAttachedToWindow())return;
        int next=budget.effective(thermal,saving);
        int old=Zoom.pressure;
        Zoom.refreshQuality(next);
        WindowManager.LayoutParams params=window.getAttributes();
        // Avoid switching display modes in the middle of a fling. Only the user's
        // lite mode, power saving and thermal protection request a 60 Hz limit.
        boolean limit=Zoom.userLight || saving || thermal>=2;
        float rate=limit?60f:0f;
        if(params.preferredRefreshRate!=rate){
            params.preferredRefreshRate=rate;
            window.setAttributes(params);
        }
        if(next!=old)root.postInvalidateOnAnimation();
    }
    void close(){
        closed=true;
        root.removeCallbacks(this);
        ViewTreeObserver ob=root.getViewTreeObserver();
        if(ob.isAlive())ob.removeOnScrollChangedListener(this);
        if(registered)try{root.getContext().unregisterReceiver(receiver);}catch(RuntimeException ignored){}
        if(Build.VERSION.SDK_INT>=29 && listener!=null)try{Heat.remove(power,listener);}catch(RuntimeException ignored){}
    }
}
