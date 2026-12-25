package lagoon;
public final class TestRust {
    public static void main(String[] args) {
        if(!RustCore.ready) throw new AssertionError("Rust library not loaded");
        int total=0;
        for(int tier=0;tier<3;tier++){
            DeviceBudget.tier=tier;
            for(int w=-2;w<=1600;w++)for(int h=-1;h<=1600;h+=31)for(int kind=0;kind<3;kind++){
                int x=w,y=h;
                if(kind==2){
                    x=y=w>18?Math.max(18,Math.round(w*(tier==0?.75f:.82f))):w;
                }else if(w>0 && h>0 && Math.max(w,h)>144){
                    float ratio=kind==1?(tier==0?.60f:tier==2?.75f:.71f):(tier==0?.68f:.78f);
                    float k=Math.max(144f/Math.max(w,h),ratio);
                    x=Math.max(1,Math.round(w*k));y=Math.max(1,Math.round(h*k));
                }
                String result=kind==2?MediaBudget.emoji(w,1):kind==1?MediaBudget.channelPhoto(w,h):MediaBudget.preview(w,h);
                if(!result.equals(x+"_"+y))throw new AssertionError(result+" "+x+"_"+y);
                total++;
            }
        }
        System.out.println("JNI Rust OK, "+total+" matching media keys");
    }
}
