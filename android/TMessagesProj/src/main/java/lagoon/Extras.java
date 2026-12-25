package lagoon;
import android.app.*;
import android.content.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
public final class Extras {
 private static final java.util.concurrent.ConcurrentHashMap<Class<?>,Map<String,java.lang.reflect.Field>> fields=new java.util.concurrent.ConcurrentHashMap<>();
 static Object field(Object o,String n)throws Exception{
  Class<?> type=o.getClass();
  Map<String,java.lang.reflect.Field> cache=fields.computeIfAbsent(type,k->new java.util.concurrent.ConcurrentHashMap<>());
  java.lang.reflect.Field f=cache.get(n);
  if(f==null){
   for(Class<?> c=type;c!=null;c=c.getSuperclass())try{
    f=c.getDeclaredField(n);f.setAccessible(true);cache.put(n,f);break;
   }catch(NoSuchFieldException ignored){}
   if(f==null)throw new NoSuchFieldException(n);
  }
  return f.get(o);
 }
 static String owner(int id)throws Exception{
  long uid=org.telegram.messenger.UserConfig.getInstance(id).getClientUserId();
  if(uid<=0)throw new IllegalStateException();
  return "archive_"+uid;
 }
 public static boolean keep(Object chat,Object msg){return History.keep(chat,msg);}
 static void archive(Activity a){
  try{
   String key=owner(Clo.account());
   SharedPreferences prefs=Zoom.prefs(a);
   Style s=new Style(a);
   LinearLayout body=s.stack(s.back,16);
   body.addView(s.text("Удалённые сообщения",22,s.ink));
   Switch toggle=new Switch(a);toggle.setText("Сохранять и показывать в чате");toggle.setTextColor(s.ink);
   toggle.setChecked(prefs.getBoolean("archive_enabled",true));
   toggle.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("archive_enabled",on).apply());
   body.addView(toggle,-1,s.dp(50));
   body.addView(s.text("Входящий текст остаётся с пометкой до перезагрузки чата. Для всех аккаунтов. До 50 текстов на аккаунт из открытых личных чатов. Секретные и исчезающие сообщения пропускаются.",14,s.muted));
   JSONArray rows=new JSONArray(prefs.getString(key,"[]"));
   if(rows.length()==0)body.addView(s.text("Здесь пока пусто",17,s.ink));
   else body.addView(s.action("Очистить журнал аккаунта",v->new AlertDialog.Builder(a).setMessage("Удалить все записи этого аккаунта?").setNegativeButton("Отмена",null).setPositiveButton("Очистить",(d,w)->{ArchiveBatch.clear(prefs,key);s.dialog.dismiss();archive(a);}).show()));
   java.text.DateFormat format=java.text.DateFormat.getDateTimeInstance(3,3);
   for(int i=0;i<rows.length();i++){
    JSONObject item=rows.getJSONObject(i);
    LinearLayout card=s.stack(s.card,12);
    card.addView(s.text((item.optBoolean("out")?"Вы":"Вам")+"  ·  "+format.format(new Date(item.getLong("at"))),13,s.blue));
    TextView t=s.text(item.getString("body"),16,s.ink);t.setTextIsSelectable(true);card.addView(t);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=s.dp(8);body.addView(card,lp);
   }
   ScrollView scroll=new ScrollView(a);scroll.addView(body);
   s.showPanel(scroll,24,0,24);
  }catch(Exception e){Style.notice(a,"Журнал недоступен");}
 }
}
