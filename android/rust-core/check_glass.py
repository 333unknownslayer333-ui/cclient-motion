from pathlib import Path
import sys
src=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(src.parent/'rust-tools/verify'))
import skia,numpy as np
code=(src/'TMessagesProj/src/main/res/raw/liquid_glass_shader.agsl').read_text()
old=code[:code.index('  // Away from rounded')] + code[code.index('  half2 radial'):]
effects=[skia.RuntimeEffect.MakeForShader(c) for c in [old,code]]
rng=np.random.default_rng(42)
count=0
peak=0
for w,h in [(192,192),(570,124),(768,216),(291,75),(901,117)]:
 bg=rng.integers(0,256,(h,w,4),dtype=np.uint8)
 bg[:,:,3]=255
 shader=skia.Image.fromarray(bg).makeShader(skia.TileMode.kClamp,skia.TileMode.kClamp,skia.SamplingOptions(skia.FilterMode.kLinear))
 for offset in [0.,.75]:
  for r in [0.,h*.15,h*.5]:
   for thick in [0.,5.,15.,32.]:
    images=[]
    for effect in effects:
     builder=skia.RuntimeShaderBuilder(effect)
     builder.setChild('img',shader)
     for name,v in dict(center=[w/2+offset,h/2+offset],size=[w/2-3,h/2-3],radius=[r,r,r,r],thickness=thick,refract_index=1.35,refract_intensity=1.2,foreground_color_premultiplied=[.08,.05,.11,.2]).items():
      builder.setUniform(name,v)
     surface=skia.Surface(w,h)
     paint=skia.Paint()
     paint.setShader(builder.makeShader())
     surface.getCanvas().drawPaint(paint)
     images.append(surface.makeImageSnapshot().toarray().astype(np.int16))
    diff=np.abs(images[0]-images[1])
    peak=max(peak,int(diff.max()))
    count+=1
print('Skia',skia.__version__,count,'comparisons, max channel difference',peak)
assert peak<=1
