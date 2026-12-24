"""Orthographic preview rendered from the actual model elements and nearest-neighbor atlas."""
from pathlib import Path
import json, math
import numpy as np
from PIL import Image,ImageDraw,ImageFont

root=Path(__file__).resolve().parents[1]
asset=root/'src/main/resources/assets/nightfall_weapons_test'
texture=np.asarray(Image.open(asset/'textures/item/nocturne_voxel.png').convert('RGB'))
model={n:json.loads((asset/f'models/item/{n}.json').read_text()) for n in ('rapier','dagger')}
def rot(a,axis):
    t=math.radians(a);c,s=math.cos(t),math.sin(t)
    if axis=='x':return np.array([[1,0,0],[0,c,-s],[0,s,c]])
    if axis=='y':return np.array([[c,0,s],[0,1,0],[-s,0,c]])
    return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def faces(e):
    a,b,c=e['from'];d,f,g=e['to']
    pts={
      'north':[(a,f,c),(d,f,c),(d,b,c),(a,b,c)],
      'south':[(d,f,g),(a,f,g),(a,b,g),(d,b,g)],
      'west':[(a,f,g),(a,f,c),(a,b,c),(a,b,g)],
      'east':[(d,f,c),(d,f,g),(d,b,g),(d,b,c)],
      'up':[(a,f,g),(d,f,g),(d,f,c),(a,f,c)],
      'down':[(a,b,c),(d,b,c),(d,b,g),(a,b,g)]
    }
    for name,quad in pts.items():
        p=np.array(quad,dtype=float)
        if 'rotation'in e:
            r=e['rotation'];o=np.array(r['origin'])
            p=(p-o)@rot(r['angle'],r['axis']).T+o
        u,v,U,V=e['faces'][name]['uv']
        uv=np.array([[u,v],[U,v],[U,V],[u,V]])* (texture.shape[1]/16)
        uv=np.roll(uv,-e['faces'][name].get('rotation',0)//90,axis=0)
        yield p,uv,name
def render(name,ang=0,scale=18,held=False,compare=False,detail=False,blade_detail=False,ground=None):
    width,height=(210,590) if blade_detail else ((160,360) if ground else (470,540) if detail else ((440,305) if held else ((250,570) if compare else (250,525))))
    out=np.full((height,width,3),[213,219,226],dtype=np.uint8)
    zbuf=np.full((height,width),np.inf)
    camera=rot(-ang,'y')@rot(8 if ang else 0,'x')
    center=np.array([8,3.2,8]) if detail else (np.array([4.5,1.0,8]) if held else np.array([8,3.4,8]))
    geometry=[(q,uv,f,e.get('shade',True),None) for e in model[name]['elements'] for q,uv,f in faces(e)]
    if blade_detail:
        center=np.array([8,12.1 if name=='rapier' else 11.6,8])
    if ground:
        k=np.array([.28]*3 if ground=='old' else model[name]['display']['ground']['scale'])
        geometry=[(8+(q-8)*k,uv,f,shade,solid) for q,uv,f,shade,solid in geometry]
        center=np.array([8,min(q[:,1].min() for q,_,_,_,_ in geometry),8])
    if compare or held:
        k=np.array(model[name]['display']['thirdperson_righthand']['scale'])
        geometry=[(8+(q-8)*k,uv,f,shade,solid) for q,uv,f,shade,solid in geometry]
        if compare:
            # Align the actual held model's lowest point to a shared baseline.
            center=np.array([8,min(q[:,1].min() for q,_,_,_,_ in geometry),8])
    if held:
        # Vanilla arm geometry in arm-local pixels, converted back into weapon-local
        # space by the inverse of the verified third-person arm/item transform.
        armrot=rot(-90,'x')@rot(180,'y')@rot(90,'y')@rot(-10,'z')
        left=name=='dagger'; cx=1 if left else -1
        target=np.array([cx,8.,0.])
        for lo,hi,color in [([cx-2,-2,-2],[cx+2,6,2],np.array([56,67,91])),([cx-2,6,-2],[cx+2,10,2],np.array([208,169,130]))]:
            arm={'from':lo,'to':hi,'faces':{f:{'uv':[0,0,1,1]} for f in ('north','south','east','west','up','down')}}
            for q,uv,f in faces(arm):
                q=8+(q-target)@armrot
                geometry.append((q,uv,f,True,color))
    for p,uv,face,shade,solid in geometry:
            q=(p-center)@camera.T
            # World y positive is up; front z is negative.
            vtx=q.copy();vtx[:,0]=q[:,0]*scale+width/2;vtx[:,1]=height-22-q[:,1]*scale
            light=1 if not shade else {'north':1,'south':.87,'west':.77,'east':.84,'up':1.10,'down':.62}[face]
            for ids in ((0,1,2),(0,2,3)):
                p1,p2,p3=vtx[list(ids)];t1,t2,t3=uv[list(ids)]
                x0=max(0,int(np.floor(min(p1[0],p2[0],p3[0]))));x1=min(width-1,int(np.ceil(max(p1[0],p2[0],p3[0]))))
                y0=max(0,int(np.floor(min(p1[1],p2[1],p3[1]))));y1=min(height-1,int(np.ceil(max(p1[1],p2[1],p3[1]))))
                if x1<x0 or y1<y0:continue
                xx,yy=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
                den=(p2[1]-p3[1])*(p1[0]-p3[0])+(p3[0]-p2[0])*(p1[1]-p3[1])
                if abs(den)<1e-9:continue
                w1=((p2[1]-p3[1])*(xx-p3[0])+(p3[0]-p2[0])*(yy-p3[1]))/den
                w2=((p3[1]-p1[1])*(xx-p3[0])+(p1[0]-p3[0])*(yy-p3[1]))/den
                w3=1-w1-w2
                z=w1*p1[2]+w2*p2[2]+w3*p3[2]
                buf=zbuf[y0:y1+1,x0:x1+1]
                mask=(w1>=-1e-7)&(w2>=-1e-7)&(w3>=-1e-7)&(z<buf)
                ty=np.clip((w1*t1[1]+w2*t2[1]+w3*t3[1]).astype(int),0,texture.shape[0]-1)
                tx=np.clip((w1*t1[0]+w2*t2[0]+w3*t3[0]).astype(int),0,texture.shape[0]-1)
                pix=np.clip((texture[ty,tx] if solid is None else solid)*light,0,255).astype(np.uint8)
                out[y0:y1+1,x0:x1+1][mask]=pix[mask] if solid is None else pix;buf[mask]=z[mask]
    return Image.fromarray(out)
canvas=Image.new('RGB',(1080,645),(234,237,241))
draw=ImageDraw.Draw(canvas)
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf';bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
draw.text((30,20),'NOCTURNE  /  VOXEL WEAPONS',font=ImageFont.truetype(bold,27),fill=(34,42,59))
draw.text((30,57),f"{sum(len(e['faces']) for e in model['rapier']['elements'])} + {sum(len(e['faces']) for e in model['dagger']['elements'])} faces   |   256 x 256 pixel atlas   |   Minecraft 1.20.1",font=ImageFont.truetype(font,17),fill=(74,82,97))
for i,(n,a) in enumerate((('rapier',0),('rapier',65),('dagger',0),('dagger',65))):
    x=25+i*260;canvas.paste(render(n,a),(x,86))
    draw.text((x+125,617),f'{n.title()}  ·  {"front" if a==0 else "angle"}',anchor='mt',font=ImageFont.truetype(font,14),fill=(55,64,80))
canvas.save(root/'Nocturne_Voxel_Preview.png')

# Illustration of the calibrated grip, not a screenshot of the Minecraft client.
grips=Image.new('RGB',(930,405),(234,237,241))
gd=ImageDraw.Draw(grips)
gd.text((25,18),'THIRD-PERSON GRIP ALIGNMENT',font=ImageFont.truetype(bold,24),fill=(34,42,59))
gd.text((25,50),'Calculated using vanilla arm and item transforms (model preview)',font=ImageFont.truetype(font,15),fill=(74,82,97))
for i,n in enumerate(('rapier','dagger')):
    x=20+460*i;grips.paste(render(n,25,19,True),(x,75))
    gd.text((x+220,388),('Right hand: rapier' if i==0 else 'Left hand: dagger'),anchor='mt',font=ImageFont.truetype(font,14),fill=(55,64,80))
grips.save(root/'Nocturne_Grip_Check.png')

# Compare physical longitudinal lengths at identical third-person model scale.
comparison=Image.new('RGB',(890,713),(234,237,241))
cd=ImageDraw.Draw(comparison)
cd.text((26,19),'HELD WEAPON SIZE  /  v0.7',font=ImageFont.truetype(bold,27),fill=(34,42,59))
cd.text((26,56),'Same scale · measured along each weapon’s long axis',font=ImageFont.truetype(font,17),fill=(74,82,97))
top=82;base=top+570-22
for name,x,lab in [('rapier',25,'RAPIER  155%'),('dagger',615,'DAGGER  65%')]:
    comparison.paste(render(name,0,18,False,True),(x,top))
    cd.text((x+125,667),lab,anchor='mt',font=ImageFont.truetype(bold,18),fill=(34,42,59))
# Vanilla standard sword axial length (Minecraft's 16×16 diagonal, third-person scale 0.85).
length=16*math.sqrt(2)*.85
ref_y=round(base-length*18)
cx=445
cd.line((cx,ref_y,cx,base),fill=(74,97,121),width=5)
cd.line((cx-19,ref_y,cx+19,ref_y),fill=(74,97,121),width=3)
cd.line((cx-19,base,cx+19,base),fill=(74,97,121),width=3)
cd.text((cx,ref_y-31),'VANILLA SWORD',anchor='mt',font=ImageFont.truetype(bold,17),fill=(34,42,59))
cd.text((cx,ref_y+22),'100%',anchor='mt',font=ImageFont.truetype(bold,24),fill=(74,97,121))
cd.text((cx,base+38),'LENGTH REFERENCE',anchor='mt',font=ImageFont.truetype(font,14),fill=(55,64,80))
comparison.save(root/'Nocturne_Size_Comparison.png')

# Larger actual-geometry hilt study, with the blade intentionally cropped.
hilt=Image.new('RGB',(1000,643),(234,237,241))
hd=ImageDraw.Draw(hilt)
hd.text((25,19),'NOCTURNE  /  ORNATE HILT v0.7',font=ImageFont.truetype(bold,27),fill=(34,42,59))
hd.text((25,57),'Swept basket, pointed crest, engraved grip, faceted violet seal',font=ImageFont.truetype(font,16),fill=(74,82,97))
for i,(ang,label) in enumerate([(0,'Front'),(46,'Three-quarter')]):
    x=20+490*i
    hilt.paste(render('rapier',ang,48,False,False,True),(x,83))
    hd.text((x+235,626),label,anchor='mt',font=ImageFont.truetype(bold,16),fill=(34,42,59))
hilt.save(root/'Nocturne_Ornate_Hilt.png')


# Current blade detail and full-scale silhouettes. Same generated model data,
# no simulated game screenshot and no borrowed graphics.
sheet=Image.new('RGB',(900,745),(234,237,241))
sd=ImageDraw.Draw(sheet)
ink=(34,42,59); muted=(74,82,97)
def label(x,y,t,size=16,center=False,heavy=False):
    sd.text((x,y),t,font=ImageFont.truetype(bold if heavy else font,size),fill=ink if heavy else muted,anchor='mt' if center else None)
label(28,20,'NOCTURNE  /  SILVER VINE',27,heavy=True)
label(29,59,'v0.7  |  Real model preview, not an in-game screenshot',16)
for i,(n,s) in enumerate([('rapier',29),('dagger',52)]):
    x=25+220*i
    sheet.paste(render(n,scale=s,blade_detail=True),(x,92))
    label(x+105,698,n.title()+' detail',18,True,True)
label(682,98,'FULL MODELS',21,True,True)
for i,(n,sc) in enumerate([('rapier',18),('dagger',18)]):
    # Shared physical scale, as held in Minecraft, with enough vertical space.
    panel=render(n,scale=15,compare=True)
    x=468+i*210
    sheet.paste(panel.crop((20,0,230,570)),(x,120))
    label(x+105,698,n.title(),17,True,True)
sheet.save(root/'Nocturne_Silver_Vine_Preview.png')
