package lagoon;
import java.nio.*;
import java.util.Random;
public final class TestScroll {
 public static void main(String[] args) {
    if(!RustCore.ready) throw new AssertionError("JNI");
    ByteBuffer b=ByteBuffer.allocateDirect(1024).order(ByteOrder.nativeOrder());
    for(ByteBuffer invalid:new ByteBuffer[]{null,ByteBuffer.allocate(16),ByteBuffer.allocateDirect(7)})
        if(RustCore.scrollRows(invalid,1,1,1,16,0,1,true)!=2)throw new AssertionError("bounds");
    for(int count:new int[]{-1,0,129})
        if(RustCore.scrollRows(b,count,1,1,16,0,1,true)!=2)throw new AssertionError("count");
    Random r=new Random(123);
    int total=0;
    for(int hz:new int[]{15,30,60,90,120,144}) {
        float wave=0;
        for(int frame=0;frame<1000;frame++){
            int dt=Math.round(1000f/hz);
            float speed=frame%50<15?0:r.nextFloat()*10-5;
            boolean scale=(frame&1)==0;
            int n=1+r.nextInt(128);
            float top=50, inv=1f/2050;
            int h=15+r.nextInt(155);
            for(int i=0;i<n;i++) b.putFloat(i*8,(i-1)*h).putFloat(i*8+4,h);
            float expected=RustCore.wave(wave,speed,dt);
            wave=RustCore.scrollRows(b,n,wave,speed,dt,top,inv,scale);
            if(Math.abs(wave-expected)>.00001f)throw new AssertionError("wave");
            if(wave==0)continue;
            for(int i=0;i<n;i++){
                float pos=Math.max(0,Math.min(1,((i-1)*h+.5f*h-top)*inv));
                float a=wave>0?pos:1-pos;
                float amount=wave*(.04f+.96f*(a*a*(3-2*a)));
                float dy=amount*h*.425f;
                float sh=Math.abs(amount)*a;
                if(Math.abs(b.getFloat(i*8)-(Math.abs(dy)<1?0:dy))>.0001f ||
                   Math.abs(b.getFloat(i*8+4)-(scale&&sh>.095f?sh:0))>.00001f)
                    throw new AssertionError(i+" at "+hz);
                total++;
            }
        }
    }
    System.out.println("Native scrolling matches "+total+" reference rows; buffer checks OK");
 }
}
