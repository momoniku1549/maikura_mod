from pathlib import Path
import math,numpy as np
from PIL import Image,ImageDraw,ImageFont
root=Path(__file__).resolve().parents[1]
src=root/'model_source/commander/create_attire.py'
# Reuse the original software rasterizer without executing any generation.
s=src.read_text();code=s[s.index('def rot(a,axis):'):s.index('# Preview of arm-responsive cloth.')]
atlas=np.asarray(Image.open(root/'model_source/commander/Noir_Commander_Atlas.png'))
scope={'math':math,'np':np,'Image':Image,'ImageDraw':ImageDraw,'ImageFont':ImageFont,'AT':atlas}
exec(code,scope)
render,txt=scope['render'],scope['txt']
canvas=Image.new('RGB',(1720,1130),(20,22,27));d=ImageDraw.Draw(canvas)
txt(d,32,20,'NOIR COMMANDER  /  v0.17 動作確認',39,True,(236,240,250))
txt(d,34,78,'MODの実際の頂点出力  •  Alex型のポーズ  •  テクスチャ付き',21)
for name,label,x,angle in [('rest','静止',28,22),('run','走行',448,141),('jump','ジャンプ',868,140),('arm','腕を上げる',1288,25)]:
    verts=np.fromfile(root.parent/'preview_streams'/f'{name}.bin',dtype='>f4').reshape(-1,4,9)
    fs=[]
    for v in verts:
        p,uv,n=v[:,:3],v[:,3:5],v[0,5:8]
        if v[0,8]:
            # Mannequin color is a constant UV into the original atlas.
            # The generator's mannequin material is at slot 22.
            uv=np.tile([(6*32+16)/256,(2*32+16)/256],(4,1))
            # use the known mannequin tint via a small separate white tile
            # added for preview only, no changes to the packaged texture.
            uv=np.tile([.99,.99],(4,1))
        fs.append(('rendered',p,uv,n,0,''))
    tex=atlas.copy();tex[-5:,-5:]=[186,183,190]
    canvas.paste(render(fs,410,950,294,(0,1.10,-.12),angle=angle,pitch=-3,bg=(58,61,69),texture=tex),(x,130))
    txt(d,x+14,145,label,21,True,(218,225,235))
txt(d,32,1096,'CPU描画検証（ゲーム画面・シェーダーではありません）',18)
canvas.save(root.parent/'Noir_Commander_Motion_v0.17.png')
