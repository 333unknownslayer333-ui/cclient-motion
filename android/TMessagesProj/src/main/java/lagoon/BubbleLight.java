package lagoon;

import android.graphics.*;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.MessageDrawable;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Dictation.DictationGlow;

public final class BubbleLight {
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private LinearGradient colors;
    private int accent;
    private long next, tick = -1;
    private float oldSpan;
    private int oldLeft, oldTop;

    public void draw(Canvas canvas, View cell, MessageDrawable bubble,
                     MessageDrawable.PathDrawParams cache, float alpha, boolean parent) {
        Rect bounds = bubble.getBounds();
        if (bounds.isEmpty() || alpha <= 0 || !canvas.isHardwareAccelerated()) return;
        int tint = Theme.getColor(Theme.key_chat_messagePanelSend);
        if (colors == null || tint != accent) {
            accent = tint;
            tick = -1;
            int a = DictationGlow.hueTo(0xff659eff,tint);
            int b = DictationGlow.hueTo(0xff47dafa,tint);
            int d = DictationGlow.hueTo(0xff9a70ff,tint);
            colors = new LinearGradient(0,0,1,0,new int[]{a,b,d,a},null,Shader.TileMode.REPEAT);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setShader(colors);
        }
        boolean moving = Motion.enabled();
        long now = android.view.animation.AnimationUtils.currentAnimationTimeMillis();
        boolean scroll = ChatFlow.moving(android.os.SystemClock.uptimeMillis());
        long step = !moving ? 0 : scroll && tick >= 0 ? tick : now / 125;
        float span = Math.max(bounds.width(),bounds.height()) * 1.28f;
        if (step != tick || span != oldSpan || bounds.left != oldLeft || bounds.top != oldTop) {
            tick = step;
            oldSpan = span;
            oldLeft = bounds.left;
            oldTop = bounds.top;
            float phase = (tick % 240) / 240f;
            matrix.setScale(span,span);
            matrix.postRotate(28);
            matrix.postTranslate(bounds.left - phase*span*.8829476f,bounds.top - phase*span*.4694716f);
            colors.setLocalMatrix(matrix);
        }
        stroke.setStrokeWidth(Math.max(1f,AndroidUtilities.density*.68f));
        stroke.setAlpha((int)(Math.min(1f,alpha)*(Theme.isCurrentThemeDark()?105:90)));
        canvas.drawPath(bubble.makePath(cache),stroke);
        if (moving && now>=next && cell.hasWindowFocus() && cell.isShown() &&
                cell.getWindowVisibility()==View.VISIBLE && cell.getParent() instanceof View) {
            View list=(View)cell.getParent();
            if (cell.getBottom()>0 && cell.getTop()<list.getHeight()) {
                long delay=scroll ? 260-now%125 : 125-now%125;
                next=now+delay;
                (parent?list:cell).postInvalidateDelayed(delay);
            }
        }
    }
}
