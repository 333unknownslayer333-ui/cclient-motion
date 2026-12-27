package lagoon;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.View;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import org.telegram.ui.Cells.ChatMessageCell;
import java.lang.ref.WeakReference;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC.Message;
import org.telegram.SQLite.SQLiteCursor;
import static lagoon.Extras.field;

public final class History {
 static volatile Context context;
 static final Map<String,History> stores=new HashMap<>();
 static final Set<Object> removed=Collections.newSetFromMap(new WeakHashMap<>());
 static final Map<View,WeakReference<Bin>> dimmed=new WeakHashMap<>();
 static final ExecutorService files=Executors.newSingleThreadExecutor();
 final SQLiteDatabase db;
 final File root;
 final int account;
 final String owner;
 private History(int a,String key){
  account=a;owner=key;
  root=new File(context.getNoBackupFilesDir(),key);
  root.mkdirs();
  db=SQLiteDatabase.openOrCreateDatabase(new File(root,"history.db"),null);
  db.enableWriteAheadLogging();
  db.execSQL("CREATE TABLE IF NOT EXISTS deleted(d INTEGER,m INTEGER,t INTEGER,data BLOB,PRIMARY KEY(d,m))");
 }
 static synchronized History store(int a)throws Exception {
  String key=Extras.owner(a);
  History h=stores.get(key);
  if(h==null||h.account!=a)stores.put(key,h=new History(a,key));
  return h;
 }
 static volatile SharedPreferences settings;
 static boolean enabled(){
  SharedPreferences prefs=settings;
  return prefs!=null&&prefs.getBoolean("archive_enabled",true);
 }
 static boolean eligible(long d){
  return d!=0 && d>-1099511627776L && d<1099511627776L
    && (DialogObject.isUserDialog(d)||DialogObject.isChatDialog(d));
 }
 static boolean ordinaryGroup(TLRPC.Chat group){
  return group!=null&&!group.broadcast&&!group.forum&&!group.monoforum&&!group.noforwards;
 }
 static boolean timeline(ChatActivity chat){
  long d=chat.getDialogId();
  return eligible(d)&&chat.getChatMode()==ChatActivity.MODE_DEFAULT&&!chat.isThreadChat()
      &&(d>0||ordinaryGroup(chat.getCurrentChat()));
 }
 static void failed(Throwable e){android.util.Log.w("cclient","History "+e.getClass().getSimpleName());}
 public static void deleted(Object storage,long dialog,ArrayList<Integer> ids,boolean ignored,int mode){
  if(mode!=0||(dialog!=0&&!eligible(dialog))||ids==null||ids.isEmpty()||!enabled())return;
  StringBuilder list=new StringBuilder();
  for(Integer id:ids)if(id!=null&&id>0){
   if(list.length()>0)list.append(',');
   list.append(id.intValue());
  }
  if(list.length()>0)capture(storage,dialog,(dialog==0?"is_channel=0":"uid="+dialog)+" AND mid IN ("+list+")");
 }
 public static void through(Object storage,long dialog,int maxId){
  if(enabled()&&maxId>0&&eligible(dialog))capture(storage,dialog,"uid="+dialog+" AND mid<="+maxId);
 }
 public static void dialog(Object storage,int mode,long d){
  if(enabled()&&eligible(d)&&(mode==0||mode==1))capture(storage,d,"uid="+d);
 }
 private static boolean canStoreGroup(Object storage,int account,long d){
  TLRPC.Chat group=MessagesController.getInstance(account).getChat(-d);
  if(group==null)group=((org.telegram.messenger.MessagesStorage)storage).getChat(-d);
  return ordinaryGroup(group);
 }
 private static void capture(Object storage,long dialog,String where){
  try{
   int account=(Integer)field(storage,"currentAccount");
   // Exclude broadcast feeds and protected groups before scanning message blobs.
   if(dialog<0&&!canStoreGroup(storage,account,dialog))return;
   History h=store(account);
   org.telegram.SQLite.SQLiteDatabase source=(org.telegram.SQLite.SQLiteDatabase)field(storage,"database");
   HashMap<Long,Boolean> groups=dialog==0?new HashMap<>():null;
   SQLiteCursor rows=source.queryFinalized("SELECT uid,mid,data FROM messages_v2 WHERE mid>0 AND uid!=0 AND uid>-1099511627776 AND uid<1099511627776 AND "+where);
   try{
    if(!rows.next())return;
    h.db.beginTransactionNonExclusive();
    try{
     do{
      long d=rows.longValue(0);
      if(groups!=null&&d<0&&!groups.computeIfAbsent(d,key->canStoreGroup(storage,account,key)))continue;
      int id=rows.intValue(1);
      byte[] data=rows.byteArrayValue(2);
      try{
       Message msg=decode(data);
       if(msg==null||msg.id!=id||!allowed(msg))continue;
       h.db.execSQL("INSERT OR IGNORE INTO deleted VALUES(?,?,?,?)",new Object[]{d,id,msg.date,data});
       if(msg.media!=null)h.copyMedia(msg,d);
      }catch(Exception e){failed(e);}
     }while(rows.next());
     h.db.setTransactionSuccessful();
    }finally{
     h.db.endTransaction();
     synchronized(h.emptyFrom){h.captureVersion++;if(dialog==0)h.emptyFrom.clear();else h.emptyFrom.remove(dialog);}
    }
   }finally{rows.dispose();}
  }catch(Exception|LinkageError e){failed(e);}
 }
 static boolean allowed(Message m){
  return m.id>0&&m.action==null&&!m.noforwards&&m.ttl==0&&m.ttl_period==0
    &&(m.media==null||(m.media.ttl_seconds==0&&!MessageObject.isSecretMedia(m)));
 }
 static Message decode(byte[] bytes){
  if(bytes==null||bytes.length<4)return null;
  SerializedData reader=new SerializedData(bytes);
  return Message.TLdeserialize(reader,reader.readInt32(false),false);
 }
 File media(long d,int m){return new File(root,d+"_"+m+".media");}
 void copyMedia(Message msg,long dialog){
  File target=media(dialog,msg.id);
  if(target.exists())return;
  File src=FileLoader.getInstance(account).getPathToMessage(msg);
  if(src==null||!src.isFile()||src.length()==0)return;
  try{android.system.Os.link(src.getPath(),target.getPath());}
  catch(android.system.ErrnoException crossDevice){
   long size=src.length();
   if(root.getUsableSpace()<size+134217728L)return;
   files.execute(()->{
    File tmp=new File(root,target.getName()+".part");
    try(InputStream in=new FileInputStream(src);OutputStream out=new FileOutputStream(tmp)){
     byte[] data=new byte[65536];
     for(int n;(n=in.read(data))!=-1;)out.write(data,0,n);
     if(tmp.length()==size)tmp.renameTo(target);
    }catch(IOException ignored){}finally{tmp.delete();}
   });
  }
 }
 static final Set<android.view.ViewGroup> pending=Collections.newSetFromMap(new WeakHashMap<>());
 static void updateVisible(android.view.ViewGroup group){
  pending.remove(group);
  if(!group.isAttachedToWindow())return;
  for(int i=0;i<group.getChildCount();i++){
   View child=group.getChildAt(i);
   if(child instanceof ChatMessageCell){
    MessageObject obj=((ChatMessageCell)child).getMessageObject();
    if(removed.contains(obj))bind(child,obj);
   }
  }
 }
 static boolean keep(Object chat,Object value){
  try{
   if(!enabled()||!(value instanceof MessageObject))return false;
   MessageObject obj=(MessageObject)value;
   if(!(chat instanceof ChatActivity)||!timeline((ChatActivity)chat)||obj.getDialogId()!=((ChatActivity)chat).getDialogId()
       ||obj.messageOwner==null||!allowed(obj.messageOwner))return false;
   removed.add(obj);
   android.view.ViewGroup g=(android.view.ViewGroup)field(chat,"chatListView");
   if(g!=null&&g.isAttachedToWindow()&&pending.add(g))g.postOnAnimation(()->updateVisible(g));
   return true;
  }catch(Exception|LinkageError e){return false;}
 }
 static final class Bin extends Drawable implements View.OnLayoutChangeListener {
  final ChatMessageCell cell;
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  final float dp;
  Bin(ChatMessageCell cell){
   this.cell=cell;
   dp=cell.getResources().getDisplayMetrics().density;
   setBounds(0,0,cell.getWidth(),cell.getHeight());
   paint.setStrokeCap(Paint.Cap.ROUND);
   paint.setStrokeJoin(Paint.Join.ROUND);
   cell.addOnLayoutChangeListener(this);
   cell.getOverlay().add(this);
  }
  public void onLayoutChange(View v,int l,int t,int r,int b,int x,int y,int z,int w){
   setBounds(0,0,r-l,b-t);
  }
  public void draw(Canvas c){
   MessageObject obj=cell.getMessageObject();
   if(obj==null||obj.messageOwner==null||!removed.contains(obj))return;
   float x=obj.messageOwner.out?cell.getBackgroundDrawableLeft()-12*dp:cell.getBackgroundDrawableRight()+12*dp;
   float y=Math.max(cell.getBackgroundDrawableTop()+10*dp,cell.getBackgroundDrawableBottom()-15*dp);
   x=Math.max(10*dp,Math.min(cell.getWidth()-10*dp,x));
   y=Math.max(10*dp,Math.min(cell.getHeight()-10*dp,y));
   int saved=c.save();
   c.translate(x,y);c.scale(dp*.84f,dp*.84f);
   paint.setStyle(Paint.Style.FILL);paint.setColor(0xe6282931);
   c.drawCircle(0,0,9,paint);
   paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.25f);
   c.drawLine(-4.5f,-3,4.5f,-3,paint);
   c.drawLine(-1.5f,-5,1.5f,-5,paint);
   c.drawRoundRect(-3.3f,-3,3.3f,4.6f,1,1,paint);
   c.drawLine(-1.1f,-.9f,-1.1f,2.4f,paint);
   c.drawLine(1.1f,-.9f,1.1f,2.4f,paint);
   c.restoreToCount(saved);
  }
  public void setAlpha(int a){}
  public void setColorFilter(ColorFilter f){}
  public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
 public static void bind(View cell,Object message){
  if((removed.isEmpty()&&dimmed.isEmpty())||!(cell instanceof ChatMessageCell))return;
  if(removed.contains(message)){
   if(!dimmed.containsKey(cell))dimmed.put(cell,new WeakReference<>(new Bin((ChatMessageCell)cell)));
   ((ChatMessageCell)cell).setArchivedMessage(true);
  }else if(!dimmed.isEmpty()){
   WeakReference<Bin> ref=dimmed.remove(cell);
   if(ref==null)return;
   Bin bin=ref.get();
   if(bin!=null){cell.removeOnLayoutChangeListener(bin);cell.getOverlay().remove(bin);}
   ((ChatMessageCell)cell).setArchivedMessage(false);
  }
 }
 // A page is never shared between chat loads. Keep recovered messages out of
 // Telegram's list until the matching chat accepts its own notification.
 private static final class Page extends ArrayList<MessageObject>{
  Page(int capacity){super(capacity);}
  History archive;
  long dialog,epoch;
  int newest;
  ArrayList<MessageObject> extra;
 }
 private static final ExecutorService reads=Executors.newSingleThreadExecutor();
 private final java.util.concurrent.atomic.AtomicLong cleared=new java.util.concurrent.atomic.AtomicLong();
 private final android.util.LongSparseArray<Integer> emptyFrom=new android.util.LongSparseArray<>();
 private long captureVersion;
 public static ArrayList<MessageObject> page(int capacity){
  return enabled()?new Page(capacity):new ArrayList<>(capacity);
 }
 public static void deliver(Runnable task,int account,int count,long dialog,ArrayList<?> rows,int offset,int loadType){
  if(!enabled()||!(rows instanceof Page)||!eligible(dialog)){
   org.telegram.messenger.AndroidUtilities.runOnUIThread(task);
   return;
  }
  if(dialog<0){
   TLRPC.Chat group=MessagesController.getInstance(account).getChat(-dialog);
   if(group!=null&&!ordinaryGroup(group)){
    org.telegram.messenger.AndroidUtilities.runOnUIThread(task);
    return;
   }
  }
  Page page=(Page)rows;
  if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper()){
   // Some loads originate on the UI thread, not Telegram's storage/stage queues.
   reads.execute(()->prepareAndPost(task,account,count,dialog,page,offset,loadType));
  }else prepareAndPost(task,account,count,dialog,page,offset,loadType);
 }
 static void prepareAndPost(Runnable task,int account,int count,long d,Page page,int offset,int loadType){
  try{
   if(enabled())store(account).readPage(page,count,d,offset,loadType);
  }catch(Exception|LinkageError e){failed(e);}
  finally{org.telegram.messenger.AndroidUtilities.runOnUIThread(task);}
 }
 void readPage(Page page,int count,long d,int offset,int loadType){
  int min=Integer.MAX_VALUE,max=0;
  for(int i=0;i<page.size();i++){
   int id=page.get(i).messageOwner.id;
   if(id>0){min=Math.min(min,id);max=Math.max(max,id);}
  }
  // Never mix a newer page with deleted rows from before its cursor.
  boolean forward=loadType==MessagesController.LOAD_FORWARD;
  if(forward && max==0)return;
  int lower=forward ? (offset>0 && offset<max ? offset+1 : min) : (page.size()<count||max==0?0:min);
  int upper=forward || (offset>0&&loadType==0&&max>0) ? max : Integer.MAX_VALUE;
  long version;
  synchronized(emptyFrom){
   Integer floor=emptyFrom.get(d);
   if(floor!=null&&lower>=floor)return;
   version=captureVersion;
  }
  long epoch=cleared.get();
  ArrayList<MessageObject> extra=null;
  try(Cursor c=db.rawQuery("SELECT m,data FROM deleted WHERE d=? AND m BETWEEN ? AND ? ORDER BY m DESC LIMIT 150",
       new String[]{""+d,""+lower,""+upper})){
   if(!c.moveToFirst()){
    if(upper==Integer.MAX_VALUE)synchronized(emptyFrom){
     if(captureVersion==version){
      if(emptyFrom.size()>=256)emptyFrom.clear();
      emptyFrom.put(d,lower);
     }
    }
    return;
   }
   int[] live=new int[page.size()];
   for(int i=0;i<live.length;i++)live[i]=page.get(i).messageOwner.id;
   Arrays.sort(live);
   do{
    int mid=c.getInt(0);
    if(Arrays.binarySearch(live,mid)>=0)continue;
    Message m=decode(c.getBlob(1));
    if(m==null||m.id!=mid||!allowed(m))continue;
    m.dialog_id=d;m.unread=false;m.media_unread=false;m.send_state=0;
    if(m.media!=null){
     File file=media(d,mid);
     if(file.isFile())m.attachPath=file.getAbsolutePath();
    }
    if(extra==null)extra=new ArrayList<>(c.getCount());
    extra.add(new MessageObject(account,m,true,true));
   }while(c.moveToNext());
  }
  if(extra!=null){
   page.archive=this;page.epoch=epoch;page.dialog=d;page.newest=max;
   page.extra=extra;
  }
 }
 public static boolean isArchived(MessageObject message){
  return removed.contains(message);
 }
 static int compare(MessageObject a,MessageObject b){
  int diff=Integer.compare(a.messageOwner.date,b.messageOwner.date);
  return diff!=0?diff:Integer.compare(a.messageOwner.id,b.messageOwner.id);
 }
 public static Object[] merge(Object chat,Object[] args){
  try{
   if(!(args[2] instanceof Page))return args;
   Page page=(Page)args[2];
   if(page.extra==null||!(chat instanceof ChatActivity)||!timeline((ChatActivity)chat)||!enabled()||page.archive.cleared.get()!=page.epoch)return args;
   int account=(Integer)field(chat,"currentAccount");
   if(page.dialog!=(Long)args[0]||page.dialog!=(Long)field(chat,"dialog_id")
      ||account!=page.archive.account||!page.archive.owner.equals(Extras.owner(account))
      ||(Integer)field(chat,"chatMode")!=0||field(chat,"currentEncryptedChat")!=null)return args;
   boolean first=(Boolean)field(chat,"first")||((List<?>)field(chat,"messages")).isEmpty();
   if(page.isEmpty()&&!first)return args;
   boolean anchored=(Integer)args[8]==3 || (Integer)args[8]==4 || (Integer)args[5]>page.newest;
   int upper=first&&!anchored||page.newest==0?Integer.MAX_VALUE:page.newest;
   ArrayList<MessageObject> list=null;
   for(int i=0;i<page.extra.size();i++){
    MessageObject obj=page.extra.get(i);
    if(obj.messageOwner.id>upper)continue;
    if(list==null){
     list=new ArrayList<>(page.size()+page.extra.size()-i);
     list.addAll(page);
    }
    removed.add(obj);list.add(obj);
   }
   if(list==null)return args;
   boolean asc=page.size()>1&&page.get(0).messageOwner.date<page.get(page.size()-1).messageOwner.date;
   list.sort(asc?History::compare:(a,b)->compare(b,a));
   Object[] result=args.clone();result[2]=list;
   return result;
  }catch(Exception|LinkageError e){failed(e);return args;}
 }
 void clear(long d,int mid){
  String clause=d==0?null:mid==0?"d=?":"d=? AND m=?";
  String[] keys=d==0?null:mid==0?new String[]{""+d}:new String[]{""+d,""+mid};
  db.delete("deleted",clause,keys);
  cleared.incrementAndGet();
  if(mid!=0){media(d,mid).delete();return;}
  File[] all=root.listFiles();
  if(all!=null)for(File f:all){
   String n=f.getName();
   if(n.endsWith(".media")&&(d==0||n.startsWith(d+"_")))f.delete();
  }
 }
 private static final class ArchiveRows {
  final long[] ids=new long[40];
  final int[] totals=new int[40];
  final String[] texts=new String[40];
  int size;
  boolean more;
 }
 private ArchiveRows readRows(long dialog,int offset){
  String query=dialog==0?"SELECT d,count(*),max(t) FROM deleted GROUP BY d ORDER BY max(t) DESC":
      "SELECT m,data,t FROM deleted WHERE d="+dialog+" ORDER BY m DESC";
  ArchiveRows rows=new ArchiveRows();
  java.text.DateFormat format=dialog==0?null:java.text.DateFormat.getDateTimeInstance(3,3);
  try(Cursor c=db.rawQuery(query+" LIMIT 41 OFFSET "+offset,null)){
   while(c.moveToNext()){
    if(c.getPosition()==40){rows.more=true;break;}
    int i=rows.size;
    rows.ids[i]=c.getLong(0);
    if(dialog==0)rows.totals[i]=c.getInt(1);
    else{
     Message m=decode(c.getBlob(1));
     if(m==null)continue;
     String time=format.format(new Date(c.getLong(2)*1000L));
     rows.texts[i]=(m.out?"Вы":"Вам")+" · "+time+"\n"+(m.message==null||m.message.isEmpty()?"Вложение":m.message);
    }
    rows.size++;
   }
  }
  return rows;
 }
 private static int panelRequest;
 static void open(Activity a){load(a,null,0,0);}
 void panel(Activity a,long dialog,int offset){load(a,this,dialog,offset);}
 static void load(Activity a,History previous,long dialog,int offset){
  int account=Clo.account(),request=++panelRequest;
  reads.execute(()->{
   try{
    History h=store(account);
    if(previous!=null && previous!=h)return;
    long version=h.cleared.get();
    ArchiveRows rows=h.readRows(dialog,offset);
    a.runOnUiThread(()->{
     if(a.isDestroyed()||a.isFinishing()||request!=panelRequest||version!=h.cleared.get())return;
     try{
      if(h.owner.equals(Extras.owner(Clo.account())))h.show(a,dialog,offset,rows);
     }catch(Exception e){Style.notice(a,"История недоступна");}
    });
   }catch(Exception e){
    a.runOnUiThread(()->{if(!a.isDestroyed()&&request==panelRequest)Style.notice(a,"История недоступна");});
   }
  });
 }
 void show(Activity a,long dialog,int offset,ArchiveRows rows){
  Style s=new Style(a);
  LinearLayout body=s.stack(s.back,16);
  body.addView(s.text(dialog==0?"Удалённые сообщения":"Сохранённая переписка",21,s.ink));
  if(dialog==0){
   Switch toggle=new Switch(a);
   toggle.setText("Сохранять в переписке");toggle.setTextColor(s.ink);
   toggle.setChecked(enabled());
   toggle.setOnCheckedChangeListener((b,on)->Zoom.prefs(a).edit().putBoolean("archive_enabled",on).apply());
   body.addView(toggle,-1,s.dp(52));
   body.addView(s.text("В личных чатах и обычных группах удалённые сообщения остаются на своём месте с маленькой корзиной. Копии хранятся на устройстве до ручной очистки. Настройка общая для всех аккаунтов. Секретные чаты, защищённые и исчезающие сообщения исключены.",14,s.muted));
  }else{
   body.addView(s.action("Открыть в чате →",v->{
    try{
     if(!owner.equals(Extras.owner(Clo.account())))return;
     Bundle args=new Bundle();args.putLong(dialog>0?"user_id":"chat_id",Math.abs(dialog));
     org.telegram.ui.ChatActivity chat = new org.telegram.ui.ChatActivity(args);
     ((org.telegram.ui.LaunchActivity) a).presentFragment(chat);
     s.dialog.dismiss();
    }catch(Exception e){Style.notice(a,"Не удалось открыть чат");}
   }));
  }
  if(rows.size==0)body.addView(s.text("Здесь пока пусто",16,s.muted));
  if(offset>0)body.addView(s.action("← Новее",v->{s.dialog.dismiss();panel(a,dialog,offset-40);}));
  for(int i=0;i<rows.size;i++){
   long id=rows.ids[i];
   if(dialog==0){
    MessagesController controller=MessagesController.getInstance(account);
    TLRPC.User user=id>0?controller.getUser(id):null;
    TLRPC.Chat group=id<0?controller.getChat(-id):null;
    String first=group!=null?group.title:user==null?null:user.first_name;
    String name=first==null||first.isEmpty()?"Диалог "+id:first+" · "+id;
    body.addView(s.action(name+"  ("+rows.totals[i]+")  →",v->{s.dialog.dismiss();panel(a,id,0);}));
   }else{
    TextView row=s.text(rows.texts[i],15,s.ink);
    row.setAlpha(.65f);row.setPadding(0,s.dp(10),0,s.dp(10));
    row.setOnLongClickListener(v->{confirm(a,s,dialog,(int)id);return true;});
    body.addView(row);
   }
  }
  if(rows.more)body.addView(s.action("Старее →",v->{s.dialog.dismiss();panel(a,dialog,offset+40);}));
  if(rows.size>0)body.addView(s.action(dialog==0?"Очистить копии аккаунта":"Очистить копии диалога",v->confirm(a,s,dialog,0)));
  if(dialog==0&&Zoom.prefs(a).contains(owner))body.addView(s.action("Старый журнал",v->{s.dialog.dismiss();Extras.archive(a);}));
  if(dialog!=0)body.addView(s.action("Все диалоги",v->{s.dialog.dismiss();panel(a,0,0);}));
  ScrollView scroll=new ScrollView(a);scroll.addView(body);s.showPanel(scroll,24,460,24);
 }
 void confirm(Activity a,Style s,long d,int mid){
  String what=mid!=0?"эту копию":d==0?"все новые локальные копии аккаунта":"все локальные копии диалога";
  new AlertDialog.Builder(a).setMessage("Удалить "+what+"?").setNegativeButton("Отмена",null)
   .setPositiveButton("Удалить",(dlg,which)->{
    s.dialog.dismiss();
    files.execute(()->{
     clear(d,mid);
     a.runOnUiThread(()->{if(!a.isDestroyed()&&!a.isFinishing())open(a);});
    });
   }).show();
 }
}
