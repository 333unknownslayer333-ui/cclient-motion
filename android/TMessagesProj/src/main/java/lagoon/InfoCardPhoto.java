package lagoon;

import android.graphics.*;

public final class InfoCardPhoto {
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private Bitmap bitmap;
    private float width, height;
    private int tintSurface;

    public void set(Bitmap value) {
        bitmap = value;
        image.setShader(value == null ? null : new BitmapShader(value, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        width = 0;
    }

    public boolean hasPhoto() {
        return bitmap != null;
    }

    public boolean draw(Canvas canvas, RectF bounds, float radius, int surface) {
        if (bitmap == null || bounds.isEmpty()) return false;
        if (width != bounds.width() || height != bounds.height() || surface != tintSurface) {
            width = bounds.width();
            height = bounds.height();
            float photoWidth = width * .74f;
            float scale = Math.max(photoWidth / bitmap.getWidth(), height / bitmap.getHeight());
            matrix.setScale(scale, scale);
            matrix.postTranslate(width - (photoWidth + scale * bitmap.getWidth()) / 2, (height - scale * bitmap.getHeight()) / 2);
            image.getShader().setLocalMatrix(matrix);
            tintSurface = surface;
            int rgb = surface & 0xffffff;
            tint.setShader(new LinearGradient(width * .26f, 0, width, height * .08f,
                    new int[]{rgb | 0xff000000, rgb | 0xee000000, rgb | 0x99000000, rgb | 0x39000000},
                    new float[]{0f, .22f, .60f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.drawRoundRect(0, 0, width, height, radius, radius, image);
        canvas.drawRoundRect(0, 0, width, height, radius, radius, tint);
        canvas.restore();
        return true;
    }
}
