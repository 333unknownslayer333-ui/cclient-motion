package lagoon;

/** Stateless Rust calculations. The Java paths also support unsupported ABIs and host tests. */
final class RustCore {
    static final boolean ready = load();
    private static boolean load() {
        try {
            System.loadLibrary("ccore");
            return device(false,4096,256,8)==1 && dimensions(100,50,1,0)==((100L<<32)|50L)
                    && window(0,1,0,20,500)==1 && duration(200)==160
                    && wave(0,0,16)==0 && lens(1)==1 && curve(0,.5f)==.875f
                    && jpegTarget(1280,960,1,640,480)==((640L<<32)|480L);
        } catch (LinkageError | SecurityException unavailable) {
            return false;
        }
    }
    static native int device(boolean low,long ram,long heap,int cores);
    static native long dimensions(int width,int height,int tier,int kind);
    static native int window(int level,int bad,int good,int count,long span);
    static native int duration(int ms);
    static native float lens(float t);
    static native float wave(float wave,float speed,int dt);
    static native long jpegTarget(int w,int h,int sample,float fw,float fh);
    static native float curve(int mode,float t);
    static native boolean cancelSwipe(float x,float vx,float vy,float threshold,boolean modern);
    static native int settle(float distance,int width,boolean cancel,boolean modern);
    static native int fling(int velocity,float unit);
    static native int blocks(int lines,int per);
    static native int cache(int mb,boolean low);
    static native int trim(int limit,int used);
    static native byte sortRows(java.nio.ByteBuffer buffer,int count);
    static native float scrollRows(java.nio.ByteBuffer rows,int n,float wave,float speed,int dt,
                                   float top,float invRange,boolean scale);
    static native int springs(java.nio.ByteBuffer buf,float lift,float drag,float dt);
    static native boolean timeline(java.nio.ByteBuffer buf,int mode,int ms);
    static native int decodeSample(float w,float h,float x,float y,int mode);
    private RustCore() {}
}
