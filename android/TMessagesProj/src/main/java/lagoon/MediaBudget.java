package lagoon;

/** Filter keys only: never cache media or message references here. */
public final class MediaBudget {
    private static final Size[] keys=new Size[256];
    private static final Size[] squares=new Size[145];
    private static final class Size {
        final int w,h;
        final String key;
        String thumb, feed;
        Size(int width,int height){w=width;h=height;key=w+"_"+h;}
    }
    private static Size find(int w,int h){
        if(w==h && w>0 && w<squares.length) {
            Size square=squares[w];
            if(square==null)squares[w]=square=new Size(w,w);
            return square;
        }
        int index=(w*31+h*17+(h>>>3))&255;
        Size old=keys[index];
        if(old!=null && old.w==w && old.h==h) return old;
        Size size=new Size(w,h);
        keys[index]=size;
        return size;
    }
    public static String key(int w,int h){return find(w,h).key;}
    public static String thumbnail(int w,int h){
        Size size=find(w,h);
        String thumb=size.thumb;
        if(thumb==null)size.thumb=thumb=size.key+"_b";
        return thumb;
    }
    private static String nativeKey(int w,int h,int kind){
        long pair=RustCore.dimensions(w,h,DeviceBudget.tier,kind);
        return key((int)(pair>>>32),(int)pair);
    }
    public static String preview(int w,int h){
        if(RustCore.ready)return nativeKey(w,h,0);
        return preview(w,h,DeviceBudget.tier==DeviceBudget.LOW?.68f:.78f);
    }
    // Distinct filter for the channel list only. Never change the viewer key.
    public static String feedPhoto(int w,int h){
        if(!RustCore.ready)return channelPhoto(w,h);
        long pair=RustCore.dimensions(w,h,DeviceBudget.tier,1);
        Size size=find((int)(pair>>>32),(int)pair);
        String feed=size.feed;
        if(feed==null)size.feed=feed=size.key+"_cc";
        return feed;
    }
    public static String channelPhoto(int w,int h){
        // Absolute dp scale, applied once to the full feed image only.
        if(RustCore.ready)return nativeKey(w,h,1);
        int tier=DeviceBudget.tier;
        return preview(w,h,tier==DeviceBudget.LOW?.60f:tier==DeviceBudget.HIGH?.75f:.71f);
    }
    private static String preview(int w,int h,float factor){
        int edge=Math.max(w,h);
        if(w<=0 || h<=0 || edge<=144)return key(w,h);
        // Keep small previews intact, preserve aspect ratio and avoid the <=90dp icon path.
        float scale=Math.max(144f/edge,factor);
        return key(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
    }
    public static String emoji(int dp,int type){
        if(RustCore.ready && (type==0||type==1))return nativeKey(dp,dp,2);
        // Only the two chat caches. Keep layout, playback and full-size exports unchanged.
        if((type==0||type==1) && dp>18)dp=Math.max(18,Math.round(dp*(DeviceBudget.tier==DeviceBudget.LOW?.75f:.82f)));
        return key(dp,dp);
    }
}
