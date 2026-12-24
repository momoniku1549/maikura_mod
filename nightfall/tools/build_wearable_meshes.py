"""Convert authoring models to original lightweight wearable mesh streams and item sprites.
Format NFW1: group count (int BE); per group ASCII name length + name, limb id and slot, flags,
quad count, then quad vertices as 5 BE floats (px x/y/z, u/v).
Neutral coordinate system uses vanilla humanoid head/body pivot: x right, y down, z back.
Each original quad is retained, including duplicated last vertices for triangles.
"""
from pathlib import Path
import json,struct,math
from PIL import Image,ImageDraw
ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'src/main/resources/assets/nightfall'
M=A/'mesh';T=A/'textures/armor';I=A/'textures/item';J=A/'models/item'
for d in [M,T,I,J]:d.mkdir(parents=True,exist_ok=True)
def group_type(name,coat):
    # slot indices: HEAD=0, CHEST=1, LEGS=2, FEET=3, OUTER=4
    # limb ids: body=0, head=1, rightArm=2, leftArm=3, rightLeg=4, leftLeg=5
    # flags: 1=continuous drape; 2=commander cape (skip with overcoat); 4=collar; 8=short jacket skirt
    if coat:
        limb=2 if name.startswith('Arm_L_') else 3 if name.startswith('Arm_R_') else 0
        flag=17 if name=='Coat_Skirt_Continuous' else 4 if name.startswith(('Body_Standing_Collar','Body_Collar_Edge')) else 0
        return limb,4,flag
    if name.startswith('Head_'):return 1,0,0
    if name.startswith('Arm_'):return 2 if name.startswith('Arm_L_') else 3,1,0
    if name.startswith(('Leg_','Foot_')):
        return (4 if name.split('_')[1]=='L' else 5), (2 if name.startswith('Leg_') else 3),0
    if name.startswith('DrapedMantle_'):
        return 0,1,2 | (16 if name in ('DrapedMantle_Shoulder','DrapedMantle_Body','DrapedMantle_ShoulderHem') else 32)
    if name.startswith('Cape_'):
        return 0,1,2
    return 0,1,8 if name.startswith(('Body_Jacket_Flap','Body_Back_Tail')) else 0
for dirname,name,coat,stem in [('commander','Noir_Commander',False,'commander')]:
    source=ROOT/'model_source'/dirname
    data=json.loads((source/(name+'_Geometry.json')).read_text())
    groups=[(g,fs) for g,fs in data.items() if not g.startswith('Mannequin_') and not (coat and g=='Coat_Skirt_Trim')]
    # Derive common outer anchors for the alternating outer/lining faces
    # and the sewn rim. Separate surface overlay seams are omitted: the
    # actual rim remains and no coplanar trim can flicker when cloth bends.
    if coat:
        shell=data['Coat_Skirt_Continuous']
        span_faces=len(shell)-36 # two 18-face edge caps
        outer=[tuple(p) for face in [f for i,f in enumerate(shell[:span_faces]) if i%38<36 and i%2==0] for p in face['p']]
        inner=[tuple(p) for face in [f for i,f in enumerate(shell[:span_faces]) if i%38<36 and i%2==1] for p in face['p']]
        def dist(a,b):return sum((x-y)**2 for x,y in zip(a,b))
        for i,face in enumerate(shell):
            face['anchor']=[]
            for p in face['p']:
                a=min(outer,key=lambda x:dist(x,p))
                b=min(inner,key=lambda x:dist(x,p))
                depth=0 if dist(p,a)<dist(p,b) else .20
                if i<span_faces and i%38<36:depth=.20 if i%2 else 0
                assert dist(p,a)<.0001
                face['anchor'].append((*a,depth))
    with (M/(stem+'.nfw')).open('wb') as f:
        f.write(b'NFW2'+struct.pack('>I',len(groups)))
        for g,fs in groups:
            b=g.encode('ascii')
            f.write(struct.pack('>H',len(b))+b+struct.pack('>BBBI',*group_type(g,coat),len(fs)))
            for face in fs:
                assert len(face['p'])==4 and len(face['uv'])==4
                for k,((x,y,z),(u,v)) in enumerate(zip(face['p'],face['uv'])):
                    row=(x*16,24-y*16,-z*16,u,v)
                    assert all(math.isfinite(t) for t in row)
                    f.write(struct.pack('>5f',*row))
                    if group_type(g,coat)[2]&16:
                        ax,ay,az,d=face['anchor'][k]
                        f.write(struct.pack('>4f',ax*16,24-ay*16,-az*16,d))
    (T/(stem+'.png')).write_bytes((source/(name+'_Atlas.png')).read_bytes())
    print(stem,len(groups),'groups',sum(len(f) for _,f in groups),'quads')

# Pixel art sprites, drawn specifically for the new items (not scaled screenshots).
def sprite(name,shapes):
    im=Image.new('RGBA',(16,16),(0,0,0,0));d=ImageDraw.Draw(im)
    for typ,coords,col in shapes:
        if typ=='p':d.polygon(coords,fill=col)
        elif typ=='l':d.line(coords,fill=col,width=1)
        else:d.rectangle(coords,fill=col)
    im.save(I/(name+'.png'))
    (J/(name+'.json')).write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'nightfall:item/'+name}},indent=2))
O='#1c1c22';D='#292932';M0='#40414a';H='#575860';S='#939cab';G='#b18547';C='#4e4e52';W='#646468'
sprite('commander_cap',[('p',[(2,7),(4,4),(8,2),(12,4),(14,7),(14,9),(12,10),(4,10),(2,9)],O),('p',[(3,7),(5,4),(8,3),(11,4),(13,7),(12,8),(4,8)],M0),('r',(3,8,12,9),D),('l',[(4,10),(11,10),(13,9)],H),('p',[(8,5),(9,6),(8,7),(7,6)],S)])
sprite('commander_jacket',[('p',[(5,2),(7,3),(9,3),(11,2),(14,5),(14,13),(11,14),(10,12),(6,12),(5,14),(1,13),(1,5)],O),('p',[(5,3),(7,4),(9,4),(11,3),(12,11),(3,11),(3,5)],M0),('l',[(5,3),(7,8),(9,4)],H),('l',[(5,4),(10,10)],O),('r',(4,10,11,11),D),('r',(7,10,8,11),S),('r',(2,11,3,12),H),('r',(12,11,13,12),H)])
sprite('commander_trousers',[('p',[(3,2),(12,2),(13,13),(9,14),(8,7),(7,14),(2,13)],O),('p',[(4,3),(11,3),(12,12),(10,13),(8,6),(6,13),(3,12)],M0),('r',(3,5,7,6),D),('r',(9,5,12,6),D),('r',(4,5,4,5),S),('r',(11,5,11,5),S)])
sprite('commander_boots',[('p',[(2,4),(6,4),(7,11),(7,14),(1,14),(1,11)],O),('p',[(9,4),(13,4),(14,11),(14,14),(8,14),(8,11)],O),('r',(3,5,5,11),D),('r',(10,5,12,11),D),('l',[(3,6),(5,7),(3,8),(5,9),(3,10)],H),('l',[(10,6),(12,7),(10,8),(12,9),(10,10)],H),('r',(2,12,6,13),M0),('r',(9,12,13,13),M0)])
