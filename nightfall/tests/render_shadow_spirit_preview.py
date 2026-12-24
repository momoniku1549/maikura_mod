"""Illustration from actual emitted Minecraft model vertices (CPU, not in-game screenshot)."""
from pathlib import Path
import math,numpy as np
from PIL import Image,ImageDraw,ImageFont
root=Path(__file__).resolve().parents[1]
src=(root/'model_source/commander/create_attire.py').read_text()
code=src[src.index('def rot(a,axis):'):src.index('# Preview of arm-responsive cloth.')]
# Render bright texture inlay pixels as full-bright. Both atlas maps from packaged resources.
code=code.replace('rgb=np.clip(texture[ty,tx]*shade,0,255).astype(np.uint8)','rgb=np.clip(texture[ty,tx]*shade,0,255).astype(np.uint8)\n            lm=glow[ty,tx,3]>0;rgb[lm]=glow[ty,tx,:3][lm]')
scope={'math':math,'np':np,'Image':Image,'ImageDraw':ImageDraw,'ImageFont':ImageFont,'AT':None}
exec(code,scope)
render,txt=scope['render'],scope['txt']
canvas=Image.new('RGB',(1440,980),(21,20,29));d=ImageDraw.Draw(canvas)
txt(d,40,26,'NIGHTFALL  /  影の軍団',37,True,(236,230,249))
txt(d,42,80,'Forge 1.20.1   •   3兵種の実モデルからプレビュー',22)
for i,(role,name,caption) in enumerate([('sword','影の剣兵','黒曜の刃・閉鎖型兜'),('archer','影の弓兵','深いフード・魔力弓'),('guard','影の盾兵','重装甲・紫紋の大盾')]):
    tex_path=root/'src/main/resources/assets/nightfall/textures/entity'
    tex=np.asarray(Image.open(tex_path/f'commander_spirit_{role}.png'))[:,:,:3]
    scope['glow']=np.asarray(Image.open(tex_path/f'commander_spirit_{role}_eyes.png'))
    for angle,xx,yy,w,h,scale in [(52 if role=="archer" else 36,24+i*472,127,448,565,202),(156,24+i*472,705,448,190,80)]:
        stream=root.parent/'spirit_streams'/f'role{i}.bin'
        if role=='archer' and angle==52:stream=root.parent/'spirit_streams'/'archer_aim.bin'
        vertices=np.fromfile(stream,dtype='>f4').reshape(-1,4,9)
        fs=[('model',v[:,:3],v[:,3:5],v[0,5:8],0,'') for v in vertices]
        canvas.paste(render(fs,w,h,scale,(0,1.09,.03),angle=angle,pitch=-4,bg=(34,31,45),texture=tex),(xx,yy))
    txt(d,40+i*472,135,name,28,True,(221,190,255))
    txt(d,40+i*472,172,caption,18)
txt(d,40,927,'実際の頂点出力によるソフトウェア描画。ゲーム内のシェーダー表現とは異なります。',20)
canvas.save(root.parent/'Nightfall_Shadow_Legion_v0.23.png')
