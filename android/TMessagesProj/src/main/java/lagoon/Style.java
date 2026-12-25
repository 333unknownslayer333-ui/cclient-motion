package lagoon;
import android.app.*;
import android.content.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.io.*;

public class Style {
 public static void open(Activity a){if(a==null||a.isFinishing())return;
  try{a.getClass().getMethod("presentFragment",org.telegram.ui.ActionBar.BaseFragment.class).invoke(a,new ClientSettings());}
  catch(Exception|LinkageError e){android.util.Log.e("cclient","Settings",e);notice(a,"Не удалось открыть настройки cclient");}
 }
 static final int[][] tones={{0xff225ba4,0xff117776,0xff87dfe2},{0xff6441a1,0xff993f78,0xffefb8ff},{0xff22514e,0xff28714a,0xff9ee8bf},{0xff863b41,0xffa54a26,0xffffbf99},{0xff283547,0xff52647a,0xffc7d7f0}};
 static int tone(SharedPreferences prefs){
  return Math.max(0,Math.min(tones.length-1,prefs.getInt("client_tone",0)));
 }
 final int[] accent;
 GradientDrawable gradient(int r){
  GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{accent[0],accent[1]});
  g.setCornerRadius(dp(r));return g;
 }
 static final String THEME="org.telegram.ui.ActionBar.Theme";
 final Activity a;
 final Dialog dialog;
 final float density;
 final int ink,card,back,blue,muted;
 static boolean dark(){
  try{return (Boolean)Class.forName(THEME).getMethod("isCurrentThemeDark").invoke(null);}
  catch(Exception e){return false;}
 }
 Style(Activity activity){
  a=activity;dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  density=Math.min(a.getResources().getDisplayMetrics().density,android.content.res.Resources.getSystem().getDisplayMetrics().density);
  boolean d=dark();
  ink=d?0xffedf4ff:0xff152840;card=d?0xff202c3b:0xffffffff;
  accent=tones[tone(Zoom.prefs(a))];
  back=d?0xff101720:0xffeff3f8;blue=d?accent[2]:accent[0];muted=d?0xffafbed3:0xff516782;
 }
 int dp(float x){return Math.round(x*density);}
 GradientDrawable bg(int col,int r){
  GradientDrawable g=new GradientDrawable();
  g.setCornerRadius(dp(r));
  if(!Zoom.simpleGlass&&!Zoom.light&&(col==card||col==back)){
   int alpha=col==back?225:205;
   int rgb=col&0xffffff;
   g.setOrientation(GradientDrawable.Orientation.TL_BR);
   g.setColors(new int[]{rgb|((alpha+18)<<24),rgb|(alpha<<24)});
  }else g.setColor(col);
  return g;
 }
 LinearLayout stack(int color,int pad){
  LinearLayout l=new LinearLayout(a);l.setOrientation(1);l.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));l.setBackground(bg(color==back&&!Zoom.simpleGlass&&!Zoom.light?0:color,22));return l;
 }
 TextView text(String s,int size,int color){
  TextView t=new TextView(a);t.setText(s);t.setTextColor(color);t.setTextSize(0,dp(size));t.setPadding(0,dp(4),0,dp(4));t.setGravity(Gravity.CENTER_VERTICAL);return t;
 }
 TextView action(String label,View.OnClickListener click){
  TextView t=text(label,16,blue);t.setMinHeight(dp(48));t.setOnClickListener(click);
  t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x28528cca),null,bg(-1,14)));return t;
 }
 static void importTheme(Activity a){
   try{FragmentManager fm=a.getFragmentManager();Picker p=(Picker)fm.findFragmentByTag("lagoonPicker");
    if(p==null){p=new Picker();fm.beginTransaction().add(p,"lagoonPicker").commitNow();}
    p.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),71);
   }catch(Exception e){notice(a,"Не удалось открыть файлы");}

 }
 void scale(){
  ScrollView scroll=new ScrollView(a);
  LinearLayout body=stack(back,16);scroll.addView(body);
  body.addView(text("Масштаб интерфейса",20,ink));
  LinearLayout scene=stack(dark()?0xff172335:0xffd5e5f3,12);
  TextView left=text("Увидимся в семь?",16,ink),right=text("Да, до встречи!",16,-1);
  for(TextView t:new TextView[]{left,right}){
   t.setBackground(t==left?bg(card,18):gradient(18));t.setPadding(dp(13),dp(8),dp(13),dp(8));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.gravity=t==left?Gravity.START:Gravity.END;lp.topMargin=dp(3);scene.addView(t,lp);
  }
  body.addView(scene);
  LinearLayout panel=stack(card,12);body.addView(panel);
  LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
  EditText value=new EditText(a);value.setInputType(InputType.TYPE_CLASS_NUMBER);value.setSingleLine();value.setTextColor(ink);value.setTextSize(0,dp(22));value.setSelectAllOnFocus(true);value.setGravity(Gravity.CENTER);value.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
  value.setContentDescription("Масштаб в процентах");row.addView(value,dp(74),dp(50));row.addView(text("%",18,ink));
  SeekBar bar=new SeekBar(a);bar.setMax(150);
  TextView reset=action("Сбросить",v->value.setText("100"));reset.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);row.addView(reset,new LinearLayout.LayoutParams(0,-2,1));
  panel.addView(row);panel.addView(bar,-1,dp(44));panel.addView(text("50–200%  ·  Шаг 1%",13,muted));
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar b,int n,boolean user){if(user)value.setText(""+(n+50));}
   public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
  });
  final TextView[] samples={left,right};
  value.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int x,int y,int z){}public void afterTextChanged(Editable s){}
   public void onTextChanged(CharSequence s,int x,int y,int z){
    int n=parse(s);if(n<50||n>200)return;
    if(bar.getProgress()!=n-50)bar.setProgress(n-50);for(TextView t:samples){t.setTextSize(0,dp(16*n/100f));t.setPadding(dp(13*n/100f),dp(8*n/100f),dp(13*n/100f),dp(8*n/100f));}
   }
  });
  value.setText(""+Zoom.prefs(a).getInt("zoom", Zoom.DEFAULT_PERCENT));
  TextView save=action("Применить масштаб",v->{
   int n=parse(value.getText());if(n<50||n>200){value.setError("От 50 до 200");return;}
   SharedPreferences settings = Zoom.prefs(a);
   if (n == settings.getInt("zoom", Zoom.DEFAULT_PERCENT)) {
    dialog.dismiss();
    return;
   }
   settings.edit().putInt("zoom", n).apply();
   dialog.dismiss();
   a.recreate();
  });save.setGravity(Gravity.CENTER);save.setBackground(gradient(48));PillPress.attach(save);save.setTextColor(-1);panel.addView(save);
  body.setFocusableInTouchMode(true);body.requestFocus();
  dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
  showPanel(scroll,22,430,20);
 }
 boolean showDialog(){
  if(a.isFinishing()||a.isDestroyed())return false;
  try{
   dialog.show();
  }catch(WindowManager.BadTokenException e){
   android.util.Log.w("cclient","Dialog host closed",e);
   return false;
  }
  // Android 12 PhoneWindow needs a decor view before applying background blur.
  if(android.os.Build.VERSION.SDK_INT>=31&&DeviceBudget.tier==DeviceBudget.HIGH&&!Zoom.simpleGlass&&!Zoom.light){
   try{
    dialog.getWindow().setBackgroundBlurRadius(dp(Zoom.pressure==0?18:9));
   }catch(RuntimeException | LinkageError e){
    android.util.Log.w("cclient","Window blur unavailable",e);
   }
  }
  return true;
 }
 void showPanel(View content,int radius,int maxWidth,int inset){
  dialog.setContentView(content);
  Window window=dialog.getWindow();
  window.setBackgroundDrawable(bg(back,radius));
  if(!showDialog())return;
  int available=a.getResources().getDisplayMetrics().widthPixels-dp(inset);
  window.setLayout(maxWidth>0?Math.min(dp(maxWidth),available):available,-2);
 }
 void profile(){profile(null);}
 void profile(Runnable applied){
  LinearLayout body=stack(back,16);
  body.addView(text("Оформление профиля",25,ink));
  int account=Clo.account();
  LinearLayout bannerCard=stack(card,12);
  bannerCard.addView(text("Баннер профиля",17,ink));
  ImageView bannerPreview=new ImageView(a);
  bannerPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
  bannerPreview.setBackground(bg(back,14));
  LinearLayout.LayoutParams bannerImageParams=new LinearLayout.LayoutParams(-1,dp(132));
  bannerImageParams.bottomMargin=dp(8);
  bannerCard.addView(bannerPreview,bannerImageParams);
  TextView removeBanner=action("Убрать баннер",v->ProfileBanner.remove(a,account));
  removeBanner.setVisibility(View.GONE);
  bannerCard.addView(action("Выбрать / заменить баннер",v->ProfileBanner.pick(a,account)));
  bannerCard.addView(removeBanner);
  bannerCard.addView(text("Баннер виден только на этом устройстве.",13,muted));
  body.addView(bannerCard);
  ProfileBanner.load(bannerPreview,account,bitmap->{
   bannerPreview.setImageBitmap(bitmap);
   removeBanner.setVisibility(bitmap==null?View.GONE:View.VISIBLE);
  });
  ProfileLook.controls(this,body,account,applied);
  ScrollView scroll=new ScrollView(a);scroll.addView(body);
  showPanel(scroll,22,420,24);
 }
 static int parse(CharSequence s){try{return Integer.parseInt(s.toString());}catch(Exception e){return 0;}}
 static void notice(Activity a,String msg){Toast.makeText(a,msg,Toast.LENGTH_SHORT).show();}
 public static class Picker extends Fragment {
  public Picker(){}
  public void onActivityResult(int request,int result,Intent data){
   if(request!=71||result!=-1||data==null||data.getData()==null)return;
   Activity a=getActivity();if(a==null)return;
   new Thread(()->{
    File pending=null;
    try{
     final File file=File.createTempFile("theme",".attheme",a.getCacheDir());
     pending=file;
     try(InputStream in=a.getContentResolver().openInputStream(data.getData());OutputStream out=new FileOutputStream(file)){
      byte[] buf=new byte[16384];int total=0,n;
      while((n=in.read(buf))!=-1){total+=n;if(total>16777216)throw new IOException();out.write(buf,0,n);}
     }
     byte[] header=new byte[65536];int len;
     try(InputStream in=new FileInputStream(file)){len=in.read(header);}
     if(len<1||!java.util.regex.Pattern.compile("(?m)^[a-zA-Z][a-zA-Z0-9_]*=(?:-?[0-9]+|#[A-Fa-f0-9]{6,8})\\s*$").matcher(new String(header,0,len,"UTF-8")).find()){file.delete();throw new IOException();}
     a.runOnUiThread(()->{
      try{
       if(a.isDestroyed()||a.isFinishing())return;
       String name="Lagoon "+new java.text.SimpleDateFormat("dd.MM.yy HH-mm-ss",java.util.Locale.US).format(new java.util.Date());
       Object info=Class.forName(THEME).getMethod("applyThemeFile",File.class,String.class,Class.forName("org.telegram.tgnet.TLRPC$TL_theme"),boolean.class).invoke(null,file,name,null,false);
       if(info==null)throw new IOException();
       a.getClass().getMethod("rebuildAllFragments",boolean.class).invoke(a,true);notice(a,"Тема применена");
      }catch(Exception e){notice(a,"Не удалось применить тему");}finally{file.delete();}
     });
     pending=null; // The UI callback now owns the file.
    }catch(Exception e){a.runOnUiThread(()->notice(a,"Выберите тему .attheme до 16 МБ"));}
    finally{if(pending!=null)pending.delete();}
   }).start();
  }
 }
}
