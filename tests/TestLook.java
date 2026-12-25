package lagoon;
import android.graphics.*;
import android.content.SharedPreferences;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TestLook {
 @Test public void choices(){
  SharedPreferences prefs=RuntimeEnvironment.getApplication().getSharedPreferences("ring",0);
  ProfileLook.Ring ring=new ProfileLook.Ring();
  ring.uid=42;
  for(int size:new int[]{56,144,304}){
   Set<Integer> seen=new HashSet<>();
   ring.setBounds(0,0,size,size);
   for(int i=-1;i<=8;i++){
    prefs.edit().putInt("frame_42",i).commit();
    ring.refresh(prefs);
    Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
    ring.draw(new Canvas(bitmap));
    int[] pix=new int[size*size];
    bitmap.getPixels(pix,0,size,0,0,size,size);
    assertEquals(0,bitmap.getPixel(size/2,size/2));
    if(i<0||i==8)assertArrayEquals(new int[size*size],pix);
    else {
     assertTrue(Arrays.stream(pix).anyMatch(v->v!=0));
     assertTrue(seen.add(Arrays.hashCode(pix)));
    }
   }
   assertEquals(8,seen.size());
   ring.uid=43;ring.refresh(prefs);assertEquals(-1,ring.type);ring.uid=42;
  }
 }
}
