from pathlib import Path
import tempfile,subprocess
j=Path('TMessagesProj/src/main/java')
s=(j/'org/telegram/ui/ChatActivity.java').read_text(encoding='utf8')
h=(j/'lagoon/History.java').read_text(encoding='utf8')
def body(source,signature):
 a=source.index(signature)
 b=source.index('{',a)
 depth=1
 while depth:
  b+=1
  depth+=(source[b]=='{')-(source[b]=='}')
 return source[a:b+1]
trigger=body(s,'if ((Integer) args[0] == classGuid && args.length > 3 && args[3] instanceof Integer)')
page=body(s,'if (!chatWasReset && (forwardEndReached[loadIndex] ||')
bounds=h[h.index('  boolean forward=loadType==MessagesController.LOAD_FORWARD;'):h.index('  long version;',h.index('  boolean forward=loadType==MessagesController.LOAD_FORWARD;'))]
assert 'clearSelectionMode(true);' in body(s,'private void createDeleteMessagesAlert(final MessageObject finalSelectedObject, final MessageObject.GroupedMessages finalSelectedGroup, boolean hideDimAfter)')
assert 'updateVisibleRows(suppressUpdateMessageObject);' in body(s,'public void clearSelectionMode(boolean suppressUpdateMessageObject)')
assert 'cell.setCheckBoxVisible(false, true);' in body(s,'private void updateVisibleRows(boolean suppressUpdateMessageObject)')
code="""
import java.util.*;
class Pages {
 static class MessagesController {static int LOAD_FORWARD=1;}
 static class TLRPC {static class Dialog {int top_message=450;}}
 static class MessageObject {static boolean isEphemeralMessageId(int id){return false;}}
 static final int MODE_DEFAULT=0;
 int classGuid=2,chatMode,forwardRequest=-1,olderRequest=-1,last_message_id,checks,first_unread_id,createUnreadMessageAfterId,startLoadFromMessageId;
 boolean loading,paused,loadingForward,forwardRetryUsed,isTopic,firstLoading,hideForwardEndReached;
 Object currentEncryptedChat;
 int[] minMessageId={300};
 boolean[] forwardEndReached={true};
 long dialog_id=1;
 boolean isThreadChat(){return false;}
 final ArrayList<Integer> messages=new ArrayList<>(List.of(300,299)),waitingForLoad=new ArrayList<>();
 Map<Long,TLRPC.Dialog> dialogs_dict=Map.of(1L,new TLRPC.Dialog());
 Pages getMessagesController(){return this;}
 List<Map<Integer,Boolean>> dict=List.of(new HashMap<>());
 @SuppressWarnings("unchecked") Map<Integer,Boolean>[] messagesDict=new Map[]{dict.get(0)};
 void checkScrollForLoad(boolean scroll){checks++;}
 class ListView {
  Runnable pending;
  boolean isAttachedToWindow(){return true;}
  void postOnAnimation(Runnable task){task.run();}
  void postDelayed(Runnable task,int ms){pending=task;}
 }
 ListView chatListView=new ListView();
 class Adapter {
  boolean isFiltered,isFrozen;
  int loadingDownRow=-5;
  void updateRowsSafe(){}
  void notifyItemRemoved(int i){assert i>=0;}
 }
 Adapter chatAdapter=new Adapter();
 """+body(s,'private void resetPageRequests()')+body(s,'private void resumeChatPages()')+"""
 void fail(int index){Object[] args={2,null,null,index};"""+trigger+"""}
 void received(int livePageSize,boolean isCache) {
  boolean chatWasReset=false,universalNotify=false;
  int loadIndex=0,count=50;
 """+page+"""
 }
 void bounds(int loadType,int offset,int min,int max,int count,List<Integer> page) {
 """+bounds+"""
  assert lower==301 && upper==350;
 }
 void run() {
  paused=true;resumeChatPages();assert checks==0;
  paused=false;resumeChatPages();assert !forwardEndReached[0] && last_message_id==450 && checks==1;
  received(50,false);assert !forwardEndReached[0];
  received(4,true);assert !forwardEndReached[0];
  received(4,false);assert forwardEndReached[0];
  messagesDict[0].put(450,true);resumeChatPages();assert forwardEndReached[0];
  loadingForward=loading=true;forwardRequest=12;olderRequest=13;waitingForLoad.addAll(List.of(12,13));
  fail(11);assert loadingForward && loading;
  fail(12);assert !loadingForward && loading && forwardRetryUsed && !waitingForLoad.contains(12);
  chatListView.pending.run();assert checks==3;
  fail(13);assert !loading && waitingForLoad.isEmpty();
  loadingForward=loading=true;forwardRequest=14;olderRequest=15;waitingForLoad.addAll(List.of(14,15));
  resetPageRequests();assert !loadingForward && !loading && waitingForLoad.isEmpty();
  bounds(1,300,305,350,50,List.of(305,350));
  System.out.println("OK: resume, already visible, real page counts, cache, out-of-order failures, retry, cancellation, archive bounds");
 }
 public static void main(String[] args){new Pages().run();}
}
"""
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Pages.java';p.write_text(code,encoding='utf8')
 subprocess.run(['java','-ea',str(p)],check=True)
print('OK: deletion callback -> clearSelectionMode -> visible checkbox reset (source check)')
