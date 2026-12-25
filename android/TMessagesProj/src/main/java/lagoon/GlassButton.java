package lagoon;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** A thin optical coating on flat controls. Keeps the native selector, text and touch targets. */
public final class GlassButton extends Drawable {
    public static volatile int themeRevision;

    /** Draw after the control background and before its label or icon. */
    public static final class Surface {
        private final LiquidLight light = new LiquidLight();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LinearGradient gradient = new LinearGradient(0, 0, 0, 1,
                new int[]{0x168fa7c8, 0x048fa7c8, 0x120b1b38},
                new float[]{0, .52f, 1}, Shader.TileMode.CLAMP);
        private final Matrix matrix = new Matrix();
        private float top, bottom;

        public Surface() {
            paint.setShader(gradient);
        }

        public void draw(Canvas canvas, float left, float y, float right, float end,
                         float radius, int alpha) {
            if (Zoom.simpleGlass || alpha <= 0 || right <= left || end <= y) return;
            if (top != y || bottom != end) {
                top = y;
                bottom = end;
                matrix.setScale(1f, end - y);
                matrix.postTranslate(0f, y);
                gradient.setLocalMatrix(matrix);
            }
            paint.setAlpha(alpha);
            canvas.drawRoundRect(left, y, right, end, radius, radius, paint);
            light.draw(canvas,left,y,right,end,radius,null,alpha/255f);
        }
    }
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LiquidLight light = new LiquidLight();
    private final RectF rect = new RectF();
    private final float density;
    private float radius, press;
    private final Matrix transform = new Matrix();
    private final LinearGradient coat = new LinearGradient(0,0,0,1,
            new int[]{0x008fa7c8,0x0c8fa7c8,0x038fa7c8,0x0c0b1b38,0x000b1b38},
            new float[]{0,.17f,.49f,.87f,1}, Shader.TileMode.CLAMP);
    private int opacity = 255;
    private ValueAnimator animator;

    public static void attach(View view) {
        if (view == null || view.getForeground() != null) return;
        view.setForeground(new GlassButton(view.getResources().getDisplayMetrics().density));
    }

    private GlassButton(float dp) {
        density = dp;
        fill.setShader(coat);
    }

    @Override protected void onBoundsChange(Rect b) {
        if (b.isEmpty()) { rect.setEmpty(); return; }
        rect.set(b);
        radius = Math.min(rect.width(), rect.height()) * .5f;
        if (rect.width() > rect.height() * 1.4f) radius = Math.min(radius, 25 * density);
        transform.setScale(1f, b.height());
        transform.postTranslate(0, b.top);
        coat.setLocalMatrix(transform);
    }

    @Override public boolean isStateful() { return true; }
    @Override protected boolean onStateChange(int[] states) {
        boolean down = false;
        for (int state : states) if (state == android.R.attr.state_pressed) down = true;
        float target = down ? 1f : 0f;
        if (animator != null) animator.cancel();
        if (target == press) return false;
        if (Zoom.simpleGlass || !Motion.enabled() || !isVisible()) {
            press = target;
            return true;
        }
        if (animator == null) {
            animator = new ValueAnimator();
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> {
                press = (Float)a.getAnimatedValue();
                invalidateSelf();
            });
        }
        animator.setFloatValues(press,target);
        animator.setDuration(down ? MotionTiming.PRESS : MotionTiming.RELEASE);
        animator.start();
        return true;
    }

    @Override public void jumpToCurrentState() {
        if (animator != null && animator.isStarted()) animator.end();
    }
    @Override public void draw(Canvas c) {
        if (Zoom.simpleGlass || rect.isEmpty()) return;
        fill.setAlpha((int)(opacity*(.68f+.32f*press)));
        if (press <= 0f) {
            c.drawRoundRect(rect, radius, radius, fill);
            light.draw(c,rect.left,rect.top,rect.right,rect.bottom,radius,null,opacity/255f*.82f);
            return;
        }
        int save = c.save();
        c.scale(1-.024f*press,1-.045f*press,rect.centerX(),rect.centerY());
        c.drawRoundRect(rect,radius,radius,fill);
        light.draw(c,rect.left,rect.top,rect.right,rect.bottom,radius,null,opacity/255f*(.82f+.18f*press));
        c.restoreToCount(save);
    }
    @Override public int getAlpha() { return opacity; }
    @Override public void setAlpha(int a) { opacity = a; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter f) { fill.setColorFilter(f); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
