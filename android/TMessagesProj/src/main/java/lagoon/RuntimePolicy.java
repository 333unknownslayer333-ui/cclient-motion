package lagoon;

public final class RuntimePolicy {
    private RuntimePolicy(){}
    public static boolean cancelSwipe(float x,float vx,float vy,float threshold,boolean modern){
        if(RustCore.ready)return RustCore.cancelSwipe(x,vx,vy,threshold,modern);
        return (x<threshold || modern && vx< -1000) && (vx<3500 || Math.abs(vx)<Math.abs(vy));
    }
    public static int settle(float distance,int width,boolean cancel,boolean modern){
        if(RustCore.ready)return RustCore.settle(distance,width,cancel,modern);
        int min=cancel?(modern?320:120):(modern?380:50);
        int ms=Math.min(380,Math.max(min,(int)((cancel?320f:200f)/Math.max(1,width)*distance)));
        return ms-ms/5;
    }
    public static int fling(int velocity,float dp){
        float unit=2400f*dp;
        if(RustCore.ready)return RustCore.fling(velocity,unit);
        float v=Math.abs((float)velocity);
        if(unit<=0||v<=unit)return velocity;
        float excess=v-unit;
        return (int)Math.copySign(unit+excess*(1-.18f*excess/v),velocity);
    }
    public static int blocks(int lines,int per){
        if(lines<=0 || per<=0)return 0;
        if(lines<=per)return 1;
        if(RustCore.ready && (per==5||per==10))return RustCore.blocks(lines,per);
        return 1+(lines-1)/per;
    }
    public static int cache(int mb,boolean low){
        if(RustCore.ready)return RustCore.cache(mb,low);
        return Math.min(mb<192?15:low?24:30,Math.max(1,mb/7))*1048576;
    }
    public static int trim(int limit,int used){
        if(limit<1048576||used<=limit)return limit;
        if(RustCore.ready)return RustCore.trim(limit,used);
        return limit-Math.min(limit>>6,524288);
    }
}
