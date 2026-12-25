import sys
from pathlib import Path
src=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(src.parent/'rust-tools/verify'))
import skia,numpy as np
new=(src/'TMessagesProj/src/main/java/lagoon/LiquidLight.java').read_text('utf8').split('"""')[1]
old=new[:new.index('// Skip the angular')]+'float t=params.z;\n'+new[new.index('float a=atan'):]
effects=[skia.RuntimeEffect.MakeForShader(s) for s in [old,new]]
worst,count,skip,total=0,0,0,0
for w,h in [(192,192),(570,124),(768,216),(291,75),(901,117)]:
 for night in [0.,1.]:
  for t in [0.,17.,2700.]:
   images=[]
   for effect in effects:
    b=skia.RuntimeShaderBuilder(effect)
    for k,v in dict(box=[w*.5,h*.5,w*.5-10,h*.5-10],params=[h*.4,2.7,t,night],cold=[.15,.42,1.,1.],midTone=[.2,.83,1.,1.],warm=[.45,.21,1.,1.]).items():
     b.setUniform(k,v)
    surface=skia.Surface(w,h)
    p=skia.Paint()
    p.setShader(b.makeShader())
    surface.getCanvas().clear(0xff202030)
    surface.getCanvas().drawPaint(p)
    images.append(surface.makeImageSnapshot().toarray().astype(np.int16))
   d=np.abs(images[0]-images[1])
   worst=max(worst,int(d.max()));count+=1
   total+=w*h;skip+=int((d.max(axis=2)==0).sum())
print(count,'renders, max channel difference',worst,'unchanged pixels',skip,'/',total)
assert worst<=2
