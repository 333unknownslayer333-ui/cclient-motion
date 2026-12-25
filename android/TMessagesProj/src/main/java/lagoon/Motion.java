package lagoon;
import android.animation.*;
import android.app.Activity;
import android.graphics.*;

import android.os.*;

import android.view.*;
import android.widget.*;
import java.util.*;

final class Motion implements ViewTreeObserver.OnPreDrawListener {
 static final WeakHashMap<Activity,Boolean> installed=new WeakHashMap<>();
 static void install(final Activity a){
  if(installed.put(a,true)!=null)return;
  new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){
   if(a.isFinishing()||a.isDestroyed())return;
   Window window=a.getWindow();
   if(window.getDecorView().isAttachedToWindow())new Motion(window);
   else window.getDecorView().post(()->{
    if(!a.isFinishing() && !a.isDestroyed() && window.getDecorView().isAttachedToWindow())new Motion(window);
   });
  }});
 }
 final View root;

 final WeakHashMap<View,State> states=new WeakHashMap<>();
 final ArrayList<View> active=new ArrayList<>(4);
 long frame;
 int budget,slots; long maxArea;
 final Quality quality;
 static boolean blur;
 Motion(Window window){
  View v=root=window.getDecorView();
  blur=Build.VERSION.SDK_INT>=31 && Zoom.prefs(v.getContext()).getBoolean("blur",false);
  quality=new Quality(window);

  v.getViewTreeObserver().addOnPreDrawListener(this);
  v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
   public void onViewAttachedToWindow(View view){}
   public void onViewDetachedFromWindow(View view){
    ViewTreeObserver ob=view.getViewTreeObserver();
    if(ob.isAlive()){

     ob.removeOnPreDrawListener(Motion.this);
    }
    view.removeOnAttachStateChangeListener(this);
    for(View entry:active)FX.set(entry,0);
    active.clear();states.clear();
    quality.close();
   }
  });
 }
 static boolean enabled(){return Build.VERSION.SDK_INT<26 || ValueAnimator.areAnimatorsEnabled();}
 static class State {float x,y,sx,sy,r;long time,seen;int blur;}
 static class FX {
  static RenderEffect[] effects=new RenderEffect[9];
  static void set(View v,int code){
   if(code!=0&&effects[code]==null){
    float r=0.52f*(code>4?code-4:code);
    effects[code]=RenderEffect.createBlurEffect(code>4?0.25f:r,code>4?r:0.25f,Shader.TileMode.CLAMP);
   }
   v.setRenderEffect(effects[code]);
  }
 }
 public boolean onPreDraw(){
  long now=SystemClock.uptimeMillis();
  boolean moving=ChatFlow.moving(now)||Zoom.exiting();
  quality.sample(now,moving);
  boolean render=blur && !moving && !Zoom.userLight && Zoom.pressure==0;
  if(!render && active.isEmpty())return true;
  frame++;
  if(render && enabled() && root.hasWindowFocus() && root.isHardwareAccelerated()){
   int tier=DeviceBudget.tier;
   maxArea=(long)root.getWidth()*root.getHeight()/(tier==DeviceBudget.LOW?6:3);
   budget=tier==DeviceBudget.LOW?24:active.isEmpty()?40:80;
   slots=tier==DeviceBudget.HIGH?2:1;
   walk(root,0,now);
  }else if(active.isEmpty())return true;
  for(int i=active.size()-1;i>=0;i--){
   View v=active.get(i);State s=states.get(v);
   if(s.seen!=frame||s.blur==0){FX.set(v,0);s.blur=0;active.remove(i);}
  }
  if(!active.isEmpty())root.postInvalidateOnAnimation(0,0,1,1);
  return true;
 }
 void walk(View v,int depth,long now){
  if(depth>20||slots==0||budget--<=0||v.getVisibility()!=View.VISIBLE)return;
  int width=v.getWidth(),height=v.getHeight();
  if(width==0||height==0||v.getAlpha()==0)return;
  if(v instanceof SurfaceView||v instanceof TextureView||v instanceof EditText)return;
  if(width>32 && height>32 && (long)width*height<=maxArea){
   float x=v.getX()-v.getScrollX(),y=v.getY()-v.getScrollY();
   float sx=v.getScaleX(),sy=v.getScaleY(),r=v.getRotation();
   State s=states.get(v);
   if(s==null){s=new State();states.put(v,s);}
   long dt=now-s.time;
   int b=0;
   if(dt>0&&dt<35&&s.seen==frame-1&&(x!=s.x||y!=s.y||sx!=s.sx||sy!=s.sy||r!=s.r)){
    float spin=Math.abs(r-s.r)*.0087f;
    float dx=Math.abs(x-s.x)+width*(spin+.5f*Math.abs(sx-s.sx));
    float dy=Math.abs(y-s.y)+height*(spin+.5f*Math.abs(sy-s.sy));
    float distance=Math.max(dx,dy);
    if(distance<240){
     int speed=Math.min(4,(int)(distance*2f/dt));
     if(speed>0)b=speed+(dy>dx?4:0);
    }
   }
   s.sx=sx;s.sy=sy;s.r=r;
   s.x=x;s.y=y;s.time=now;s.seen=frame;
   if(b!=0&&b!=s.blur){FX.set(v,b);if(s.blur==0)active.add(v);}
   s.blur=b;
   if(b!=0){slots--;return;}
  }
  if(v instanceof ViewGroup){
   ViewGroup g=(ViewGroup)v;
   for(int i=g.getChildCount()-1;i>=0&&budget>0&&slots>0;i--)walk(g.getChildAt(i),depth+1,now);
  }
 }
}
