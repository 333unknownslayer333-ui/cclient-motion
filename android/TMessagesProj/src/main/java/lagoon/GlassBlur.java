package lagoon;

import android.graphics.RenderEffect;
import android.graphics.Shader;

/** Loaded only by GlassSourceRenderNode on API 31+. Blur effects have no view input. */
public final class GlassBlur {
    private static final float[] radii=new float[12];
    private static final RenderEffect[] effects=new RenderEffect[radii.length];
    private static int next;
    public static synchronized RenderEffect radius(float r){
        for(int i=0;i<effects.length;i++){
            if(radii[i]==r && effects[i]!=null)return effects[i];
        }
        RenderEffect effect=RenderEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP);
        radii[next]=r;
        effects[next]=effect;
        next=(next+1)%effects.length;
        return effect;
    }
}
