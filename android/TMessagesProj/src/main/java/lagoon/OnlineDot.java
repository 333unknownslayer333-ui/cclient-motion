package lagoon;

import android.graphics.*;

public final class OnlineDot {
    private static final Paint bead = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint glint = new Paint(Paint.ANTI_ALIAS_FLAG);
    static {
        bead.setShader(new RadialGradient(-.26f, -.44f, 1.55f,
                new int[]{0xfff0dfff,0xffbd8aff,0xff9348f6,0xff7025d7,0xffd5aaff},
                new float[]{0,.26f,.58f,.8f,1}, Shader.TileMode.CLAMP));
        glint.setColor(0xcaffffff);
    }
    private OnlineDot() {}
    public static void draw(Canvas c, float x, float y, float radius) {
        if (radius <= 0) return;
        int save = c.save();
        c.translate(x,y);
        c.scale(radius,radius);
        c.drawCircle(0,0,1,bead);
        if (!Zoom.simpleGlass) {
            c.drawOval(-.50f,-.76f,.19f,-.49f,glint);
            c.drawCircle(.49f,.52f,.09f,glint);
        }
        c.restoreToCount(save);
    }
}
