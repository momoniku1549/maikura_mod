from pathlib import Path
import math,numpy as np
from PIL import Image,ImageDraw,ImageFont
root=Path(__file__).resolve().parents[1]
s=(root/'model_source/commander/create_attire.py').read_text()
code=s[s.index('def rot(a,axis):'):s.index('# Preview of arm-responsive cloth.')]
atlas=np.asarray(Image.open(root/'model_source/commander/Noir_Commander_Atlas.png'))
scope={'math':math,'np':np,'Image':Image,'ImageDraw':ImageDraw,'ImageFont':ImageFont,'AT':atlas}
exec(code,scope)
render,txt=scope['render'],scope['txt']
canvas=Image.new('RGB',(1440,1110),(20,22,27));d=ImageDraw.Draw(canvas)
txt(d,26,15,'NOIR COMMANDER  /  v0.19 通常移動の安定化',30,True,(236,240,250))
txt(d,28,55,'60 Hz Verlet / PBD  •  実際のMOD描画頂点出力',18)
for idx,(name,label,angle) in enumerate([('rest','静止',145),('run','疾走',130),('turn','方向転換',130),('stop','急停止',130),('settle','停止後',32),('jump','ジャンプ',125),('fall','着地・移動',135),('attack','腕を上げる',25)]):
    x=16+(idx%4)*356;y=94+(idx//4)*495
    verts=np.fromfile(root.parent/'preview_streams'/f'{name}.bin',dtype='>f4').reshape(-1,4,9)
    fs=[]
    for v in verts:
        p,uv,n=v[:,:3],v[:,3:5],v[0,5:8]
        if v[0,8]:uv=np.tile([.99,.99],(4,1))
        fs.append(('rendered',p,uv,n,0,''))
    tex=atlas.copy();tex[-5:,-5:]=[186,183,190]
    canvas.paste(render(fs,342,470,168,(0,1.10,-.18),angle=angle,pitch=-3,bg=(58,61,69),texture=tex),(x,y))
    txt(d,x+12,y+8,label,20,True,(218,225,235))
txt(d,28,1084,'CPU描画検証（実際のゲーム画面ではありません）',16)
canvas.save(root.parent/'Noir_Commander_Physics_v0.19.png')
