package lagoon;
import android.graphics.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TestCard {
 @Test public void photo(){
  Bitmap src=Bitmap.createBitmap(300,100,Bitmap.Config.ARGB_8888);
  src.eraseColor(Color.RED);
  Paint p=new Paint();p.setColor(Color.RED);
  new Canvas(src).drawRect(100,0,200,100,p);
  Bitmap out=Bitmap.createBitmap(150,300,Bitmap.Config.ARGB_8888);
  Canvas c=new Canvas(out);
  InfoCardPhoto card=new InfoCardPhoto();
  RectF r=new RectF(10,10,110,110);
  assertFalse(card.draw(c,r,25,Color.BLACK));
  card.set(src);
  assertTrue(card.draw(c,r,25,Color.BLACK));
  assertEquals(0,out.getPixel(10,10));
  assertEquals(0,out.getPixel(15,60)&255);
  assertEquals(Color.BLACK,out.getPixel(15,60)); assertTrue(Color.red(out.getPixel(104,60))>160); assertTrue(Color.red(out.getPixel(60,60))<80);
  r.offset(0,120);
  card.draw(c,r,25,Color.WHITE);
  assertEquals(Color.WHITE,out.getPixel(15,180)); assertTrue(Color.blue(out.getPixel(104,180))<100);
  card.set(null);
  assertFalse(card.draw(c,r,25,Color.BLACK));
 }
}

