package lagoon;
import android.graphics.*;
import android.view.*;
import android.view.animation.AnimationUtils;
import java.util.WeakHashMap;

public final class TabLens {
 private static final WeakHashMap<ViewGroup,TabLens> lenses=new WeakHashMap<>();
 private final Paint fill=new Paint(3);
 private final RectF rect=new RectF();
 private float x,w,from,fromW;
 private long since;
 private int width,height;
 private boolean moving;
 private TabLens(){}
 private static TabLens get(ViewGroup bar){
  TabLens lens=lenses.get(bar);
  if(lens==null){lens=new TabLens();lenses.put(bar,lens);}
  return lens;
 }
 public static void show(ViewGroup bar,Canvas canvas,View tab){
  if(tab==null||tab.getWidth()==0)return;
  get(bar).paint(bar,canvas,tab.getX()+tab.getWidth()/2f,tab.getWidth(),false,System.identityHashCode(tab));
 }
 public static void drag(ViewGroup bar,Canvas canvas,float x,float width){
  if(width>0)get(bar).paint(bar,canvas,x,width,true,0);
 }
 private void paint(ViewGroup v,Canvas c,float target,float size,boolean drag,int selection){
  int bw=v.getWidth(),bh=v.getHeight();
  if(bw<5||bh<5)return;
  boolean resize=width!=bw||height!=bh;
  if(!resize && !drag && !moving && !dragged && selection==active && lastFrame!=0){
   x=target;w=size;return;
  }
  long now=AnimationUtils.currentAnimationTimeMillis();
  boolean reduced=Zoom.userLight||!Motion.enabled();
  if(resize||reduced||lastFrame==0||now-lastFrame>8000 && !v.hasWindowFocus()){
   x=target;w=size;moving=false;dragged=false;
   width=bw;height=bh;lastFrame=now;active=selection;power=0;return;
  }
  lastFrame=now;
  float opacity,stretch=0,merge=0;
  if(drag){
   dragged=true;moving=false;x=target;w=size;
   opacity=1;
  }else{
   if(dragged||selection!=active){
    release=dragged;dragged=false;active=selection;
    from=x;fromW=w;since=now;moving=true;startPower=power;
   }
   float t=moving?(now-since)/(float)(release?MotionTiming.PRESS:MotionTiming.RELEASE):1f;
   if(t>=1){moving=false;power=0;x=target;w=size;return;}
   float ease=RustCore.ready?RustCore.lens(t):1-(1-t)*(1-t)*(1+.45f*t);
   x=from+(target-from)*ease;w=fromW+(size-fromW)*ease;
   merge=smooth(release?t:(t-.39f)/.61f);
   opacity=(startPower+(1-startPower)*smooth(t/.19f))*(1-merge);
   stretch=4*t*(1-t)*(release?.015f:.046f);
   v.postInvalidateOnAnimation();
  }
  power=opacity;
  if(opacity<.012f)return;
  float dp=v.getResources().getDisplayMetrics().density;
  float h=Math.max(1f,(bh-v.getPaddingTop()-v.getPaddingBottom())*.475f);
  h+=(bh*.5f-v.getPaddingTop()*.54f-h)*merge;
  float half=Math.max(h,Math.min(bw*.5f-dp,w*(.47f+stretch+.065f*merge)));
  float cx=Math.max(half+dp,Math.min(x,bw-half-dp));
  float cy=bh*.5f;
  rect.set(cx-half,cy-h,cx+half,cy+h);
  if(DeviceBudget.tier!=DeviceBudget.LOW&&!Zoom.simpleGlass&&android.os.Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&v.getBackground()!=null&&now>=retryAt){
   try{
    if(optics==null)optics=new Optics();
    ((Optics)optics).draw(v,c,rect,opacity);
   }catch(RuntimeException problem){optics=null;retryAt=now+2000;android.util.Log.w("TabLens","Refraction unavailable",problem);}
  }
  fill.setColor(Color.argb((int)(10*opacity),180,197,225));
  c.drawRoundRect(rect,h,h,fill);
 }
 private static float smooth(float t){
  t=Math.min(1,Math.max(0,t));return t*t*(3-2*t);
 }
 private long lastFrame;
 private int active;
 private float power,startPower;
 private boolean release;
 private boolean dragged;
 private long retryAt;
 private Object optics;
 static final class Optics{
  int lastWidth,lastHeight;
  float lastPower=-1;
  final RenderNode node=new RenderNode("TabLens");
  final RuntimeShader shader=new RuntimeShader("uniform shader img; uniform float2 halfSize; uniform float power; half4 main(float2 uv){float2 p=uv-halfSize; float r=halfSize.y; float2 q=p-float2(clamp(p.x,r-halfSize.x,halfSize.x-r),0.0); float t=clamp(length(q)/max(1.0,r),0.0,1.0); float rim=smoothstep(0.52,1.0,t); float2 shift=(p*0.044+q*rim*0.13)*power; half4 color=img.eval(uv-shift); return color*(power*(1.0-smoothstep(0.95,1.0,t)));}");
  void draw(View v,Canvas c,RectF rect,float opacity){
   int l=Math.round(rect.left),t=Math.round(rect.top),w=Math.round(rect.width()),h=Math.round(rect.height());
   if(w<h||h<2)return;
   node.setPosition(l,t,l+w,t+h);
   Canvas b=node.beginRecording(w,h);
   try{b.translate(-l,-t);v.getBackground().draw(b);}finally{node.endRecording();}
   // Position changes on every drag. Shader inputs only change on resize or fade.
   if(lastWidth!=w || lastHeight!=h || lastPower!=opacity){
    if(lastWidth!=w || lastHeight!=h)shader.setFloatUniform("halfSize",w*.5f,h*.5f);
    if(lastPower!=opacity)shader.setFloatUniform("power",opacity);
    node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader,"img"));
    lastWidth=w;lastHeight=h;lastPower=opacity;
   }
   c.drawRenderNode(node);
  }
 }
}
