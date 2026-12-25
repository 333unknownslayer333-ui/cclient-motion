package lagoon;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/** Snapshot only the immutable fields needed by the journal. Never retain a chat or view. */
final class ArchiveBatch {
    private static final ThreadPoolExecutor io=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,
            new LinkedBlockingQueue<Runnable>(),r->new Thread(r,"cclient-archive"));
    private static final java.util.Map<String,ArchiveBatch> batches=new java.util.HashMap<>();
    private final LinkedHashMap<String,Record> pending=new LinkedHashMap<>();
    private final SharedPreferences prefs;
    private final String key;
    private static final class Record {
        final String tag,body;
        final long at=System.currentTimeMillis();
        final boolean outgoing;
        Record(String tag,String body,boolean outgoing){
            this.tag=tag;this.body=body;this.outgoing=outgoing;
        }
    }
    ArchiveBatch(SharedPreferences prefs,String key){this.prefs=prefs;this.key=key;}
    static synchronized void add(SharedPreferences prefs,String key,String tag,String body,boolean out){
        ArchiveBatch batch=batches.get(key);
        if(batch==null){
            batch=new ArchiveBatch(prefs,key);
            batches.put(key,batch);
            io.execute(batch::flush);
        }
        LinkedHashMap<String,Record> items=batch.pending;
        items.remove(tag);
        items.put(tag,new Record(tag,body,out));
        if(items.size()>50)items.remove(items.keySet().iterator().next());
    }
    static synchronized void clear(SharedPreferences prefs,String key){
        batches.remove(key);
        prefs.edit().remove(key).apply();
    }
    private void flush(){
        ArrayList<Record> snapshot;
        synchronized(ArchiveBatch.class){
            if(batches.get(key)!=this)return;
            snapshot=new ArrayList<>(pending.values());
            pending.clear();
        }
        try {
            JSONArray old=new JSONArray(prefs.getString(key,"[]")),next=new JSONArray();
            java.util.HashSet<String> seen=new java.util.HashSet<>();
            for(int i=snapshot.size()-1;i>=0;i--){
                Record r=snapshot.get(i);
                seen.add(r.tag);
                next.put(new JSONObject().put("tag",r.tag).put("at",r.at)
                        .put("out",r.outgoing).put("body",r.body));
            }
            for(int i=0;i<old.length()&&next.length()<50;i++){
                JSONObject entry=old.optJSONObject(i);
                if(entry!=null && seen.add(entry.optString("tag")))next.put(entry);
            }
            String value=next.toString();
            synchronized(ArchiveBatch.class){
                if(batches.get(key)==this)prefs.edit().putString(key,value).apply();
            }
        }catch(Exception e){
            android.util.Log.w("cclient","Archive write failed: "+e.getClass().getSimpleName());
        }finally{
            synchronized(ArchiveBatch.class){
                if(batches.get(key)==this){
                    if(pending.isEmpty())batches.remove(key);
                    else io.execute(this::flush);
                }
            }
        }
    }
}
