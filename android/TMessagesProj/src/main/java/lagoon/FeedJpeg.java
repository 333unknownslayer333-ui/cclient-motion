package lagoon;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import java.io.File;
import java.io.IOException;

/** API 28+, decode worker only. Null means use the existing BitmapFactory path. */
@androidx.annotation.RequiresApi(28)
public final class FeedJpeg {
    public static int sample(float w,float h,float x,float y,int mode){
        return RustCore.ready && w>0 && h>0 && x>0 && y>0 ? RustCore.decodeSample(w,h,x,y,mode) : 0;
    }
    private FeedJpeg() {}

    public static Bitmap decode(File file, BitmapFactory.Options opts, float width, float height) {
        if (!RustCore.ready || !"image/jpeg".equals(opts.outMimeType)
                || opts.inPreferredConfig != Bitmap.Config.ARGB_8888) return null;
        final int sourceW = opts.outWidth, sourceH = opts.outHeight;
        final long target = RustCore.jpegTarget(sourceW, sourceH, opts.inSampleSize, width, height);
        if (target == 0) return null;
        final int w = (int)(target >>> 32), h = (int)target;
        try {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file), (decoder, info, source) -> {
                if (info.getSize().getWidth() != sourceW || info.getSize().getHeight() != sourceH
                        || !"image/jpeg".equals(info.getMimeType())) {
                    throw new IllegalArgumentException("Changed or rotated preview");
                }
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                decoder.setTargetSize(w, h);
            });
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }
}
