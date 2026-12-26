package lagoon;

/** Cache the common transition times outside the frame loop. */
public final class MotionTiming {
    private MotionTiming(){}
    public static int shorten(int ms){
        if(RustCore.ready)return RustCore.duration(ms);
        return ms<=80 ? ms : Math.max(80,ms-ms/5);
    }
    public static final int PAGE=shorten(150), PREVIEW=shorten(190), TABS=shorten(380);
    static final int PRESS=shorten(105), RELEASE=shorten(230);

    // Immutable tables, no JNI or allocation in the frame callback.
    public static final class Transition {
        private final float[] values;
        public final int duration;
        private Transition(int mode,int ms){
            duration=ms;
            values=new float[ms+1];
            if(RustCore.ready){
                java.nio.ByteBuffer b=java.nio.ByteBuffer.allocateDirect(4*values.length).order(java.nio.ByteOrder.nativeOrder());
                if(RustCore.timeline(b,mode,ms)){b.asFloatBuffer().get(values);return;}
            }
            for(int i=0;i<=ms;i++){
                float t=(float)i/ms;
                if(RustCore.ready)values[i]=RustCore.curve(mode,t);
                else if(mode==2)values[i]=org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_QUINT.getInterpolation(t);
                else {
                    float u=t-1;
                    values[i]=mode==1?u*u*(2.02f*u+1.02f)+1:1+u*u*u;
                }
            }
        }
        public float at(int elapsed){return values[elapsed];}
    }
    private static class Pages {static final Transition PAGE_CURVE=new Transition(0,PAGE);}
    private static class Previews {
        static final Transition OPEN=new Transition(1,PREVIEW), CLOSE=new Transition(2,PAGE);
    }
    public static Transition transition(boolean preview,boolean open){
        return preview?(open?Previews.OPEN:Previews.CLOSE):Pages.PAGE_CURVE;
    }
}
