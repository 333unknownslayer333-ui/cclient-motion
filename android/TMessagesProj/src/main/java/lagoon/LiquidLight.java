package lagoon;

import android.graphics.*;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Dictation.DictationGlow;

/** Accent reflection over the existing backdrop. No capture, timer or particle layer. */
public final class LiquidLight {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private LinearGradient edge, wash;
    private int accent;
    private boolean dark;
    private float lastW, lastH, lastX, lastY;
    private Path corners;
    private Shader lens;
    private boolean failed;
    private int blue, violet, light;

    public void rounded(Canvas canvas, float l, float t, float r, float b, float[] radii, float alpha) {
        float radius = radii[0];
        for (int i=1;i<8;i++) {
            if (radii[i] != radius) {
                if (corners == null) corners = new Path();
                corners.rewind();
                corners.addRoundRect(l,t,r,b,radii,Path.Direction.CW);
                draw(canvas,l,t,r,b,0,corners,alpha);
                return;
            }
        }
        draw(canvas,l,t,r,b,radius,null,alpha);
    }

    public void draw(Canvas c,float l,float t,float r,float b,float radius,Path shape,float alpha) {
        float w=r-l,h=b-t,dp=AndroidUtilities.density;
        if (Zoom.simpleGlass || alpha<=0 || w<4*dp || h<4*dp || dp<=0) return;
        int color=Theme.getColor(Theme.key_chat_messagePanelSend);
        boolean night=Theme.isCurrentThemeDark();
        boolean changed=edge==null || color!=accent || dark!=night;
        if (changed) {
            accent=color;
            dark=night;
            blue=DictationGlow.hueTo(0xff1f66ff,color)&0xffffff;
            violet=DictationGlow.hueTo(0xff6e54ff,color)&0xffffff;
            light=DictationGlow.hueTo(0xff38dbff,color)&0xffffff;
            float[] stops={0,.19f,.43f,.7f,1};
            edge=new LinearGradient(0,0,1,1,new int[]{0xc0000000|light,0x64000000|blue,
                0x28000000|violet,0xb0000000|violet,0x52000000|light},stops,Shader.TileMode.MIRROR);
            wash=new LinearGradient(0,0,1,1,new int[]{0x12000000|light,0x05000000|blue,
                0x19000000|blue,0x34000000|violet,0x10000000|light},stops,Shader.TileMode.MIRROR);
            lastW=-1;
        }
        // Sample only frames the host already draws.
        float time=(android.view.animation.AnimationUtils.currentAnimationTimeMillis()%3600000L)*.001f;
        if (Zoom.glassRim && shape==null && radius>0 && h<=140*dp && !failed && android.os.Build.VERSION.SDK_INT>=33 && c.isHardwareAccelerated()) {
            try {
                drawLens(c,l,t,r,b,Math.min(radius,Math.min(w,h)*.5f),dp,time,alpha,changed);
                return;
            } catch (IllegalArgumentException | IllegalStateException unsupported) {
                failed=true;
                lens=null;
            }
        }
        float x=l+w*(float)Math.sin(time*.9)*.13f;
        if(changed || lastW!=w || lastH!=h || lastX!=x || lastY!=t) {
            matrix.setScale(w,h);
            matrix.postTranslate(x,t);
            edge.setLocalMatrix(matrix);
            wash.setLocalMatrix(matrix);
            lastW=w; lastH=h; lastX=x; lastY=t;
        }
        float strength=Math.min(1f,alpha)*(dark?1f:.72f);
        if(h>110*dp) strength*=.66f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(wash);
        paint.setAlpha((int)(255*strength));
        render(c,l,t,r,b,radius,shape);
        if (!Zoom.glassRim) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setShader(edge);
        float spread=Math.min(Math.min(w,h)*.15f,6*dp);
        paint.setStrokeWidth(spread);
        paint.setAlpha((int)(39*strength));
        render(c,l,t,r,b,radius,shape);
        paint.setStrokeWidth(Math.max(1f,.72f*dp));
        paint.setAlpha((int)(213*strength));
        render(c,l,t,r,b,radius,shape);
    }

    @androidx.annotation.RequiresApi(33)
    private void drawLens(Canvas c,float l,float t,float r,float b,float radius,float dp,float time,float alpha,boolean changed) {
        if(lens==null) {
            lens=new RuntimeShader(PROGRAM);
            changed=true;
        }
        RuntimeShader shader=(RuntimeShader)lens;
        if(changed) {
            shader.setColorUniform("cold",0xff000000|blue);
            shader.setColorUniform("midTone",0xff000000|light);
            shader.setColorUniform("warm",0xff000000|violet);
        }
        shader.setFloatUniform("box",(l+r)*.5f,(t+b)*.5f,(r-l)*.5f,(b-t)*.5f);
        shader.setFloatUniform("params",radius,dp,time,dark?1f:0f);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(shader);
        paint.setAlpha((int)(255*Math.min(alpha,1f)));
        float pad=dp*6;
        c.drawRect(l-pad,t-pad,r+pad,b+pad,paint);
    }

    // Same angular waves as DictationGlow, without the voice and particle passes.
    private static final String PROGRAM="""
        uniform float4 box;
        uniform float4 params;
        layout(color) uniform half4 cold;
        layout(color) uniform half4 midTone;
        layout(color) uniform half4 warm;
        half4 main(float2 xy) {
            float2 p=xy-box.xy;
            float2 q=abs(p)-box.zw+params.x;
            float d=(length(max(q,0.0))+min(max(q.x,q.y),0.0)-params.x)/params.y;
            float2 uv=p/max(box.zw,float2(1.0));
            // Skip the angular highlights and exponential falloff in the flat interior.
            if (d>=6.0) return half4(0.0);
            float t=params.z;
            if (d < -10.0) {
                if (params.w < 0.5) return half4(0.0);
                float3 fill=mix(cold.rgb,warm.rgb,0.5+0.45*sin(uv.x*2.0+uv.y+t*0.7));
                return half4(fill*0.115,0.115);
            }
            float a=atan(uv.y,uv.x+0.00001);
            float hot=smoothstep(0.15,1.0,0.5+0.5*sin(a*2.0+t*1.15)*sin(a*3.0-t*0.73+1.7));
            float tc=t*params.w;
            float3 col=mix(cold.rgb,midTone.rgb,0.5+0.5*sin(a+tc*0.9));
            col=mix(col,warm.rgb,0.5+0.5*sin(a*2.0-tc*0.6+uv.x*1.3));
            float band=exp(-abs(d)*0.46)*(0.09+0.22*hot);
            float rim=exp(-d*d*3.6)*(0.18+0.38*hot);
            float inside=smoothstep(0.0,7.0,-d);
            col=mix(col,mix(cold.rgb,warm.rgb,0.5+0.45*sin(uv.x*2.0+uv.y+tc*0.7)),inside);
            float opacity=(band+rim+inside*0.115*params.w)*(0.65+0.35*params.w);
            opacity*=1.0-smoothstep(3.0,6.0,d);
            return half4(col*opacity,opacity);
        }
        """;

    private void render(Canvas c,float l,float t,float r,float b,float radius,Path path) {
        if(path!=null) c.drawPath(path,paint);
        else c.drawRoundRect(l,t,r,b,radius,radius,paint);
    }
}
