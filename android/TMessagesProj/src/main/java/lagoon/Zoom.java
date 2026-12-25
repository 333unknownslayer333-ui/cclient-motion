package lagoon;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.view.*;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

public class Zoom {
 static final int DEFAULT_PERCENT = 103;
 public static volatile boolean simpleGlass, light, ghost;
 public static volatile boolean compactKeyboard=true;
 public static volatile boolean localPremium;
 public static volatile boolean bubbleRim=true, glassRim=true;
 static boolean userSimple,userLight;
 static int pressure;
 static void refreshQuality(int level){
   // Only explicit user preferences change the material. Frame pressure,
   // battery saver and thermal events affect motion and refresh rate instead.
   boolean lite=userLight;
   boolean simple=lite||userSimple;
   pressure=level;
   if(simpleGlass==simple && light==lite)return;
   simpleGlass=simple;
   light=lite;
   org.telegram.utils.glass.GlassEngine.getCurrentGlassSettings();
   GlassButton.themeRevision++;
 }
 private static final WeakHashMap<Object,Long> offlineTimes=new WeakHashMap<>();
 public static synchronized boolean refreshOffline(Object controller){
   long now=android.os.SystemClock.elapsedRealtime();
   Long last=offlineTimes.get(controller);
   if(last!=null && now-last<40000)return false;
   try{
     if(Class.forName("org.telegram.messenger.ApplicationLoader").getField("mainInterfacePausedStageQueue").getBoolean(null))return false;
   }catch(Exception ignored){}
   offlineTimes.put(controller,now);
   return true;
 }
 static synchronized void setGhost(boolean on){
   offlineTimes.clear();
   ghost=on;
 }
 private static final class Exit extends WeakReference<View> implements Runnable {
   final boolean cached;
   Exit(View view,boolean cached){super(view);this.cached=cached;}
   public void run(){View v=get();if(v!=null)finishExit(v);}
 }
 private static final WeakHashMap<View,Exit> exitLayers=new WeakHashMap<>();
 private static final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
 public static void startExit(View view){
   if(view==null || !view.isHardwareAccelerated() || !view.isAttachedToWindow()
       || view.getLayerType()!=View.LAYER_TYPE_NONE || !view.isLaidOut() || exitLayers.containsKey(view))return;
   // Avoid allocating a full screen texture for a large page during the gesture.
   boolean cache=!userLight && DeviceBudget.tier==DeviceBudget.HIGH && pressure==0 &&
       (long)view.getWidth()*view.getHeight()<=2073600L;
   Exit release=new Exit(view,cache);
   exitLayers.put(view,release);
   if(cache)view.setLayerType(View.LAYER_TYPE_HARDWARE,null);
   main.postDelayed(release,750);
 }
 public static void finishExit(View view){
   Exit release=exitLayers.remove(view);
   if(release==null)return;
   main.removeCallbacks(release);
   if(release.cached && view.getLayerType()==View.LAYER_TYPE_HARDWARE)view.setLayerType(View.LAYER_TYPE_NONE,null);
 }
 static boolean exiting(){return !exitLayers.isEmpty();}
 public static void afterTransition(Object fragment,View list,Runnable update){
   list.post(new Runnable(){
     final long deadline=android.os.SystemClock.uptimeMillis()+550;
     Object layout;
     java.lang.reflect.Method transitioning;
     public void run(){
       try{
         if(transitioning==null){
           layout=fragment.getClass().getMethod("getParentLayout").invoke(fragment);
           transitioning=Class.forName("org.telegram.ui.ActionBar.INavigationLayout")
               .getMethod("isTransitionAnimationInProgress");
         }
         if(layout!=null && list.isAttachedToWindow() &&
             android.os.SystemClock.uptimeMillis()<deadline &&
             Boolean.TRUE.equals(transitioning.invoke(layout))){
           list.postOnAnimationDelayed(this,32);
           return;
         }
       }catch(ReflectiveOperationException ignored){}
       update.run();
     }
   });
 }
 static int up,down;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("lagoon_ui",0);}
 // Apply the same target to both resource sets before Telegram reads its display metrics.
 public static void reapply(Context context) {
   if (context == null) return;
   int percent;
   try {
     percent = prefs(context).getInt("zoom", Zoom.DEFAULT_PERCENT);
   } catch (IllegalStateException | SecurityException isolated) {
     return;
   }
   int base = Resources.getSystem().getDisplayMetrics().densityDpi;
   if (base <= 0) return;
   int target = Math.round(base * (Math.max(50, Math.min(200, percent)) / 100f));
   Context app = context.getApplicationContext();
   Resources resources = context.getResources();
   if (app != null && app.getResources() != resources) {
     applyDensity(app.getResources(), target);
   }
   applyDensity(resources, target);
 }

 // Keep the original dimensions across consecutive scale changes. Repeatedly
 // multiplying rounded dp values can move the captured background by several pixels.
 private static final WeakHashMap<Resources, ScaleBounds> bounds = new WeakHashMap<>();
 private static final class ScaleBounds {
   final int width, height, smallest, dpi;
   int lastWidth, lastHeight, lastSmallest;
   ScaleBounds(Configuration c, int density) {
     width = c.screenWidthDp;
     height = c.screenHeightDp;
     smallest = c.smallestScreenWidthDp;
     dpi = density;
   }
   boolean matches(Configuration c) {
     return c.screenWidthDp == lastWidth && c.screenHeightDp == lastHeight
         && c.smallestScreenWidthDp == lastSmallest;
   }
 }
 private static void applyDensity(Resources resources, int target) {
   Configuration current = resources.getConfiguration();
   int dpi = current.densityDpi > 0 ? current.densityDpi : resources.getDisplayMetrics().densityDpi;
   if (dpi <= 0 || (target == dpi && target == resources.getDisplayMetrics().densityDpi)) return;
   ScaleBounds original = bounds.get(resources);
   if (original == null || !original.matches(current)) {
     original = new ScaleBounds(current, dpi);
     bounds.put(resources, original);
   }
   Configuration cfg = new Configuration(current);
   float scale = original.dpi / (float) target;
   cfg.screenWidthDp = original.lastWidth = Math.round(original.width * scale);
   cfg.screenHeightDp = original.lastHeight = Math.round(original.height * scale);
   cfg.smallestScreenWidthDp = original.lastSmallest = Math.round(original.smallest * scale);
   cfg.densityDpi = target;
   resources.updateConfiguration(cfg, null);
 }

 public static void initialize(Application c){
   if(android.os.Build.VERSION.SDK_INT>=28
       && !c.getPackageName().equals(Application.getProcessName()))return;
   SharedPreferences settings;
   try { settings=prefs(c); }
   catch(IllegalStateException | SecurityException isolated){return;}
   if(c.getApplicationContext()!=null){
     History.context=c.getApplicationContext();
     History.settings=settings;
   }
   DeviceBudget.init(c);
   userSimple=!settings.getBoolean("glass_effect_2",android.os.Build.VERSION.SDK_INT>=33 || DeviceBudget.tier!=DeviceBudget.LOW);
   localPremium=settings.getBoolean("local_premium",false);
   glassRim=settings.getBoolean("glass_rim",true);
   bubbleRim=settings.getBoolean("bubble_rim",true);
   ghost=settings.getBoolean("ghost",false); compactKeyboard=settings.getBoolean("compact_keyboard",true);
   if (!settings.getBoolean("effects_restored_v1", false)) {
     settings.edit().putBoolean("light_mode", false)
         .putBoolean("initial_heart",settings.getAll().isEmpty())
         .putBoolean("effects_restored_v1", true).apply();
   }
   userLight = settings.getBoolean("light_mode", false);
   refreshQuality(pressure);
   reapply(c);
 }

 public static void attach(Activity activity) {
   Motion.install(activity);
   Clo.install(activity);

 }
 public static boolean key(final Activity a,KeyEvent e){
   int k=e.getKeyCode();
   if(k!=24 && k!=25)return false;
   int held=e.getAction()==0?1:0;
   if(k==24)up=held;else down=held;
   if(up*down==0 || e.getRepeatCount()!=0)return false;
   up=down=0;
   Style.open(a);
   return true;
 }

 public static int tint(int c){
   if(simpleGlass||light)return c;
   return (c&0xffffff)|(Math.min(c>>>24,130)<<24);
 }
}
