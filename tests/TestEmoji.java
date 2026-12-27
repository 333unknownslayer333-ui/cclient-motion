package lagoon;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE)
public class TestEmoji {
 @Test public void status(){
  TLRPC.User u=new TLRPC.User();
  LocalEmoji.setStatus(0,123L,null);
  assertEquals(123,((TLRPC.TL_emojiStatus)LocalEmoji.status(0,u)).document_id);
  assertNull(u.emoji_status);
  u.self=false;assertNull(LocalEmoji.status(0,u));u.self=true;
  UserConfig.premium=true;assertNull(LocalEmoji.status(0,u));UserConfig.premium=false;
  LocalEmoji.setStatus(0,125L,1);assertNull(LocalEmoji.status(0,u));
  LocalEmoji.setStatus(0,null,null);assertNull(LocalEmoji.status(0,u));
 }
 @Test public void emoji(){
  java.util.ArrayList<TLRPC.MessageEntity> wire=new java.util.ArrayList<>();
  TLRPC.TL_messageEntityCustomEmoji e=new TLRPC.TL_messageEntityCustomEmoji();
  e.document_id=1234;e.offset=1;e.length=2;wire.add(e);
  String text="x\ud83d\ude00";
  String data=LocalEmoji.extract(0,text,wire);
  assertTrue(wire.isEmpty());
  LocalEmoji.remember(0,2,-1,data);LocalEmoji.confirm(0,2,-1,50);
  assertEquals(1,LocalEmoji.display(0,2,50,text,wire).size());
  assertTrue(LocalEmoji.display(0,3,50,text,wire).isEmpty());
  assertTrue(LocalEmoji.display(0,2,50,"edited",wire).isEmpty());
  Zoom.localPremium=false;assertTrue(LocalEmoji.display(0,2,50,text,wire).isEmpty());Zoom.localPremium=true;
  assertTrue(wire.isEmpty());
 }
}
