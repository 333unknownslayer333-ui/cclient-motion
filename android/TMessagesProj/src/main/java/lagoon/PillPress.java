package lagoon;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Choreographer;
import android.view.View;
import android.widget.TextView;

/** Visual response only. Android still owns the click, drag cancellation and accessibility. */
public final class PillPress extends Drawable implements Choreographer.FrameCallback, View.OnAttachStateChangeListener {
    private final View view;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix transform = new Matrix();
    private final Spring lift = new Spring(), drag = new Spring();
    private RadialGradient glow;
    private LinearGradient highlight;
    private float x, y, anchor, offset, radiusDp;
    private boolean down, queued, transformed;
    private long lastFrame, holdUntil;
    private int alpha = 255;

    public static void attach(View view) {
        if (view.getForeground() != null) return;
        if (view instanceof TextView) ((TextView)view).setLetterSpacing(-.02f);
        view.setForeground(new PillPress(view));
    }

    public static void radius(View view, float dp) {
        if (view.getForeground() instanceof PillPress) {
            PillPress p = (PillPress)view.getForeground();
            p.radiusDp = dp;
            p.invalidateSelf();
        }
    }

    private PillPress(View v) {
        view = v;
        dp = v.getResources().getDisplayMetrics().density;
        radiusDp = 100;
        v.addOnAttachStateChangeListener(this);
    }

    @Override protected void onBoundsChange(Rect b) {
        x = anchor = b.exactCenterX();
        y = b.exactCenterY();
        highlight = new LinearGradient(0, b.top, 0, b.top + Math.max(1f, dp * .65f),
            0x55d7eaff, 0x00d7eaff, Shader.TileMode.CLAMP);
    }

    @Override public boolean isStateful() { return true; }
    @Override protected boolean onStateChange(int[] states) {
        boolean pressed = false;
        for (int s : states) if (s == android.R.attr.state_pressed) pressed = true;
        pressed &= view.isEnabled();
        if (pressed == down) return false;
        down = pressed;
        offset = 0;
        if (pressed) {
            anchor = x;
            holdUntil = System.nanoTime() + 65000000L;
        }
        schedule();
        return true;
    }

    @Override public void setHotspot(float px, float py) {
        Rect b = getBounds();
        x = Math.max(b.left, Math.min(b.right, px));
        y = Math.max(b.top, Math.min(b.bottom, py));
        if (!down) { anchor = x; return; }
        offset = (float)Math.tanh((px - anchor) / (90f * dp));
        schedule();
        invalidateSelf();
    }

    private void schedule() {
        if (queued || !view.isAttachedToWindow() || Zoom.simpleGlass || !Motion.enabled()) return;
        queued = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override public void doFrame(long now) {
        queued = false;
        if (view.getForeground() != this || !view.isShown() || Zoom.simpleGlass || !Motion.enabled()) {
            reset();
            return;
        }
        float dt = lastFrame == 0 ? 1f/120f : Math.min(.05f, (now - lastFrame) * 1e-9f);
        lastFrame = now;
        boolean held = down || now < holdUntil;
        boolean moving = advance(held ? 1 : 0, down ? offset : 0, dt);
        float stretch = Math.abs(drag.value);
        float gain = Math.min(.14f, 18f * dp / Math.max(1, view.getWidth()));
        float sx = 1 + gain * (lift.value + .35f * stretch);
        float sy = 1 + .14f * lift.value - .07f * stretch;
        float dx = 8f * dp * drag.value;
        if (Build.VERSION.SDK_INT >= 29) {
            transform.setScale(sx, sy, view.getWidth() * .5f, view.getHeight() * .5f);
            transform.postTranslate(dx, 0);
            view.setAnimationMatrix(transform);
        } else {
            view.setScaleX(sx);
            view.setScaleY(sy);
            view.setTranslationX(dx);
        }
        transformed = true;
        invalidateSelf();
        if (moving || (!down && held)) schedule();
        else if (!down) reset();
        else lastFrame = 0;
    }

    private void reset() {
        if (queued) Choreographer.getInstance().removeFrameCallback(this);
        queued = down = false;
        lastFrame = holdUntil = 0;
        lift.value = lift.velocity = drag.value = drag.velocity = offset = 0;
        if (!transformed) return;
        transformed = false;
        if (Build.VERSION.SDK_INT >= 29) view.setAnimationMatrix(null);
        else { view.setScaleX(1); view.setScaleY(1); view.setTranslationX(0); }
        invalidateSelf();
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { reset(); }
    @Override public void jumpToCurrentState() { reset(); }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty() || Zoom.simpleGlass) return;
        float r = Math.min(radiusDp * dp, Math.min(b.width(), b.height()) * .5f);
        paint.setAlpha(alpha);
        paint.setShader(highlight);
        canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
        if (lift.value <= 0) return;
        if (glow == null) glow = new RadialGradient(0, 0, 1, 0x50ffffff, 0x00ffffff, Shader.TileMode.CLAMP);
        float size = Math.max(36 * dp, b.height() * 1.65f);
        transform.setScale(size, size);
        transform.postTranslate(x, y);
        glow.setLocalMatrix(transform);
        paint.setShader(glow);
        paint.setAlpha((int)(alpha * Math.min(1f, lift.value)));
        canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
    }

    @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    private static final ThreadLocal<java.nio.ByteBuffer> state = new ThreadLocal<>();
    private boolean advance(float a,float b,float dt){
        if(RustCore.ready){
            java.nio.ByteBuffer buf=state.get();
            if(buf==null){
                buf=java.nio.ByteBuffer.allocateDirect(16).order(java.nio.ByteOrder.nativeOrder());
                state.set(buf);
            }
            buf.putFloat(0,lift.value).putFloat(4,lift.velocity).putFloat(8,drag.value).putFloat(12,drag.velocity);
            int result=RustCore.springs(buf,a,b,dt);
            if(result>=0){
                lift.value=buf.getFloat(0); lift.velocity=buf.getFloat(4);
                drag.value=buf.getFloat(8); drag.velocity=buf.getFloat(12);
                return result!=0;
            }
        }
        return lift.step(a,dt) | drag.step(b,dt);
    }
    static final class Spring {
        float value, velocity;
        boolean step(float target, float dt) {
            // Fixed upper bound on the integration step, including after a dropped frame.
            int steps = Math.max(1, (int)Math.ceil(dt * 240));
            float h = dt / steps;
            for (int i = 0; i < steps; i++) {
                velocity += ((target - value) * 920f - 41f * velocity) * h;
                value += velocity * h;
            }
            if (Math.abs(value - target) > .001f || Math.abs(velocity) > .025f) return true;
            value = target;
            velocity = 0;
            return false;
        }
    }
}
