package lagoon;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

public final class DialogOrder {
    private static final ThreadLocal<DialogOrder> local = new ThreadLocal<>();
    private ByteBuffer buffer;
    private TLRPC.Dialog[] rows;

    public static boolean sort(ArrayList<TLRPC.Dialog> list, MessagesController controller,
                               MediaDataController media, boolean unmutedFirst) {
        int n=list.size();
        if(n<96 || n>65536 || !RustCore.ready)return false;
        DialogOrder order=local.get();
        if(order==null){order=new DialogOrder();local.set(order);}
        if(order.rows==null || order.rows.length<n){
            int capacity=Integer.highestOneBit(n-1)<<1;
            order.buffer=ByteBuffer.allocateDirect(capacity*16).order(ByteOrder.nativeOrder());
            order.rows=new TLRPC.Dialog[capacity];
        }
        ByteBuffer data=order.buffer;
        long previous=Long.MAX_VALUE;
        boolean ordered=true;
        for(int i=0;i<n;i++){
            TLRPC.Dialog row=list.get(i);
            int rank=row instanceof TLRPC.TL_dialogFolder?4:0;
            if(row.pinned) rank+=2;
            else if(unmutedFirst && row.unread_count>0 && !controller.isDialogMuted(row.id,0)) rank++;
            long date=row.pinned?row.pinnedNum:DialogObject.getLastMessageOrDraftDate(row,media.getDraft(row.id,0));
            if(date<Integer.MIN_VALUE || date>Integer.MAX_VALUE)return false;
            // Descending rank and signed date, then original order for equal keys.
            long key=((long)rank<<48)|((date-Integer.MIN_VALUE)<<16)|(65535-i);
            data.putLong(i*8,key);
            if(key>previous)ordered=false;
            previous=key;
        }
        if(ordered)return true;
        int result;
        try { result=RustCore.sortRows(data,n); }
        catch(LinkageError missing){return false;}
        if(result!=1 && result!=2)return false;
        int offset=result==1?0:n*8;
        try {
            for(int i=0;i<n;i++){
                int index=65535-(int)(data.getLong(offset+i*8)&65535);
                if(index>=n)return false;
                order.rows[i]=list.get(index);
            }
            for(int i=0;i<n;i++)list.set(i,order.rows[i]);
            return true;
        } finally {java.util.Arrays.fill(order.rows,0,n,null);}
    }
}
