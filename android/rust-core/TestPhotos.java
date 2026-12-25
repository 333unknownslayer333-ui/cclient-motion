package lagoon;
public final class TestPhotos {
 public static void main(String[] args) {
    if (!RustCore.ready) throw new AssertionError();
    int hits=0;
    for (int w=160;w<4300;w+=11) for (int h:new int[]{w,w*3/4,w*4/3}) {
        for (int sample:new int[]{1,2,4,8}) for (int fw=140;fw<1560;fw+=13) {
            float fh=fw*(float)h/w;
            long target=RustCore.jpegTarget(w,h,sample,fw,fh);
            if(target==0)continue;
            int x=(int)(target>>>32), y=(int)target;
            if(x<1||y<1||x>w/sample||y>h/sample||Math.abs(x-fw)>1.01||Math.abs(y-fh)>1.01)
                throw new AssertionError(x+" "+y+" "+w+" "+h);
            hits++;
        }
    }
    for(float width:new float[]{-1,0,1,Float.MAX_VALUE,Float.NaN,Float.POSITIVE_INFINITY}){
        if(RustCore.jpegTarget(1200,900,1,width,600)!=0)throw new AssertionError();
    }
    if(hits==0 || RustCore.jpegTarget(1600,1200,2,640,640)!=0 ||
       RustCore.jpegTarget(1600,1200,2,640,480)!=(640L<<32|480))throw new AssertionError();
    for(int t=0;t<3;t++){
        DeviceBudget.tier=t;
        if(!MediaBudget.feedPhoto(360,270).equals(MediaBudget.channelPhoto(360,270)+"_cc"))throw new AssertionError();
    }
    System.out.println("OK JPEG targets="+hits+"; fallback and separate cache keys verified");
 }
}
