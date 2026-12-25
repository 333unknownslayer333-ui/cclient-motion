package lagoon;

import android.app.ActivityManager;
import android.content.Context;

/** Stable for one process so recycled rows share the same image cache keys. */
final class DeviceBudget {
    static final int LOW=0, NORMAL=1, HIGH=2;
    static volatile int tier=NORMAL;
    private static volatile boolean ready;

    static int choose(boolean lowRam,long ramMb,long heapMb,int cores) {
        if(RustCore.ready)return RustCore.device(lowRam,ramMb,heapMb,cores);
        if(lowRam || (ramMb>0 && ramMb<=3072) || heapMb<=128 || cores<=2)return LOW;
        if(ramMb>=5600 && heapMb>=256 && cores>=6)return HIGH;
        return NORMAL;
    }

    static void init(Context c){
        if(ready)return;
        try {
            ActivityManager am=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
            if(am==null)return;
            ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
            am.getMemoryInfo(info);
            Runtime runtime=Runtime.getRuntime();
            tier=choose(am.isLowRamDevice(),info.totalMem>>20,runtime.maxMemory()>>20,
                    runtime.availableProcessors());
            ready=true;
        } catch(RuntimeException ignored) {
            // Restricted processes keep the normal profile.
        }
    }
}
