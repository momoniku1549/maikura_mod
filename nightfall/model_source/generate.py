from pathlib import Path
import json, uuid, base64, random, math, hashlib
from PIL import Image, ImageDraw
from collections import OrderedDict
ROOT=Path(__file__).parent/'Nightfall_Regalia_Armor'
GEO=ROOT/'assets/nightfall/geo/nightfall_regalia.geo.json'
TEX=ROOT/'assets/nightfall/textures/armor/nightfall_regalia.png'
BB=ROOT/'blockbench'
PALETTE={
'navy':(44,45,60),'navy_l':(54,56,73),'navy_d':(33,34,48),
'cobalt':(67,80,134),'cobalt_l':(88,103,160),'cobalt_d':(50,60,102),
'ivory':(213,207,220),'ivory_l':(237,231,237),'ivory_d':(174,166,191),
'leather':(36,33,43),'leather_l':(54,48,61),'black':(24,25,33),
'gold':(190,139,57),'gold_l':(242,196,100),'gold_d':(128,88,38),
'steel':(135,145,169),'silver':(188,194,211)
}
BONES=OrderedDict()
for b,p,slot in [
('armorHead',(0,24,0),'helmet'),('armorBody',(0,24,0),'chestplate'),
('armorRightArm',(-5,22,0),'chestplate'),('armorLeftArm',(5,22,0),'chestplate'),
('armorRightLeg',(-2,12,0),'leggings'),('armorLeftLeg',(2,12,0),'leggings'),
('armorRightBoot',(-2,12,0),'boots'),('armorLeftBoot',(2,12,0),'boots')]:
    BONES[b]={'pivot':p,'slot':slot,'cubes':[],'parent':b.replace('armor','biped')}
def detail_bone(name,pivot,parent):
    BONES[name]={'pivot':pivot,'slot':BONES[parent]['slot'],'cubes':[],'parent':parent}
    return name
# Cloth chains will be attached to armorBody; sleeve fit bones permit automatic Alex/Steve width.
for side,sgn in [('Right',-1),('Left',1)]:
    detail_bone('sleeveFit'+side,(sgn*4,22,0),'armor'+side+'Arm')
detail_bone('waistBow',(0,13.02,2.65),'armorBody')
C=[]
def cube(b,n,f,t,mat,pattern='cloth',rot=None,pivot=None):
    assert all(a<z for a,z in zip(f,t)), (n,f,t)
    d={'bone':b,'name':n,'from':list(f),'to':list(t),'mat':mat,'pattern':pattern,'rotation':rot or [0,0,0],'pivot':pivot or [(a+z)/2 for a,z in zip(f,t)]}
    C.append(d);BONES[b]['cubes'].append(d)
    return d
H='armorHead'; B='armorBody'
# Wide soft cap, offset crown, stepped rounded corners.
cube(H,'beret_lower_brim',(-3.88,31.71,-4.64),(3.88,32.32,4.64),'ivory_d','edge')
cube(H,'beret_brim_left',(-4.80,31.72,-3.75),(-3.88,32.30,3.75),'ivory_d','edge')
cube(H,'beret_brim_right',(3.88,31.72,-3.75),(4.80,32.30,3.75),'ivory_d','edge')
cube(H,'beret_band',(-3.74,32.25,-4.36),(3.74,33.13,4.36),'navy_d','band')
cube(H,'beret_band_left',(-4.55,32.28,-3.72),(-3.74,33.12,3.72),'navy_d','band')
cube(H,'beret_band_right',(3.74,32.28,-3.72),(4.55,33.12,3.72),'navy_d','band')
cube(H,'beret_band_blue_rim',(-3.76,32.28,-4.40),(3.76,32.48,4.40),'cobalt_d','band')
cube(H,'beret_band_blue_left',(-4.59,32.28,-3.74),(-3.76,32.48,3.74),'cobalt_d','band')
cube(H,'beret_band_blue_right',(3.76,32.28,-3.74),(4.59,32.48,3.74),'cobalt_d','band')
cube(H,'beret_crown_base',(-4.88,33.04,-3.83),(4.65,33.92,4.1),'ivory','cloth')
cube(H,'beret_crown_front_back',(-4.14,33.04,-4.62),(3.98,33.79,4.67),'ivory','cloth')
cube(H,'beret_crown_mid',(-4.42,33.78,-3.61),(4.15,34.51,4.17),'ivory_l','cloth')
cube(H,'beret_crown_round_ends',(-3.7,33.79,-4.12),(3.6,34.45,4.56),'ivory','cloth')
cube(H,'beret_top',(-3.37,34.48,-2.95),(3.08,34.88,3.65),'ivory_l','cloth')
# Distinct brass compass badge and short back ribbon.
cube(H,'cap_pin_brass',(-3.58,32.55,-4.79),(-2.5,33.63,-4.30),'gold','metal',rot=[0,0,45])
cube(H,'cap_pin_blue_center',(-3.28,32.88,-4.87),(-2.8,33.35,-4.75),'cobalt_d','metal',rot=[0,0,45])
cube(H,'back_ribbon_knot',(-.72,32.10,4.29),(.72,33.18,4.66),'navy_d','edge')
cube(H,'ribbon_left_fold',(-2.15,32.0,4.36),(-.6,33.0,4.74),'navy','edge')
cube(H,'ribbon_right_fold',(.6,32.0,4.36),(2.15,33.0,4.74),'navy','edge')
cube(H,'left_ribbon_tail',(-1.47,29.5,4.19),(-.42,32.21,4.60),'navy_d','seam',rot=[0,0,-8],pivot=[-.65,32.2,4.4])
cube(H,'right_ribbon_tail',(.42,29.85,4.21),(1.47,32.22,4.62),'navy_d','seam',rot=[0,0,8],pivot=[.65,32.2,4.4])
# Fitted jacket, very shallow applique; underlying Minecraft torso stays the same size.
cube(B,'coat_torso_shell',(-4.075,11.96,-2.075),(4.075,24.03,2.075),'navy','cloth')
cube(B,'waistcoat_front',(-2.62,12.15,-2.17),(2.62,22.85,-2.065),'ivory','vest')
cube(B,'shirt_high_collar',(-1.62,22.45,-2.28),(1.62,24.10,-2.16),'ivory_l','cloth')
cube(B,'center_cravat',(-.43,20.94,-2.37),(.43,23.60,-2.26),'navy_d','cloth')
cube(B,'cravat_knot',(-.60,23.03,-2.42),(.60,23.64,-2.35),'navy_d','cloth')
for sg in [-1,1]:
    k='r' if sg<0 else 'l'
    def X(lo,hi): return (lo,hi) if sg>0 else (-hi,-lo)
    # Continuous diagonal soft lapel rather than stepped armor layers.
    a,b=X(1.28,2.42)
    cube(B,k+'_lapel',(a,19.0,-2.29),(b,24.0,-2.17),'navy_l','cloth',
         [0,0,sg*12],[sg*1.85,23.9,-2.2])
    a,b=X(1.28,1.42)
    cube(B,k+'_lapel_piping',(a,19.03,-2.32),(b,23.98,-2.29),'cobalt','cloth',
         [0,0,sg*12],[sg*1.85,23.9,-2.2])
    a,b=X(2.61,4.05)
    cube(B,k+'_coat_front_edge',(a,12.05,-2.19),(b,23.89,-2.075),'navy','seam')
    a,b=X(2.81,3.82)
    cube(B,k+'_rear_coat_seam',(a,12.0,2.075),(b,23.8,2.13),'navy','seam')
# Minimal clasp and belt. Flat embroidery and stitching replace hardware layers.
cube(B,'brass_clasp_plate',(-1.97,18.22,-2.52),(-.83,19.36,-2.31),'gold','metal',rot=[0,0,45])
cube(B,'clasp_inset',(-1.70,18.48,-2.57),(-1.10,19.08,-2.51),'cobalt_d','metal',rot=[0,0,45])
for i in range(3):
    y=17.95-i*.36; x=-1.52-i*.25
    cube(B,'chain_link_'+str(i),(x-.10,y-.10,-2.38),(x+.10,y+.14,-2.29),'gold','cloth')
for i,y in enumerate([14.95,16.35,17.75,19.15]):
    cube(B,'waistcoat_button_'+str(i),(-.15,y,-2.25),(.15,y+.31,-2.16),'gold_d','metal')
cube(B,'waist_belt',(-4.13,12.00,-2.26),(4.13,12.66,2.23),'leather','cloth')
cube(B,'offcenter_buckle',(1.20,12.09,-2.42),(2.06,12.58,-2.25),'gold','metal')
cube(B,'buckle_center',(1.39,12.21,-2.45),(1.88,12.46,-2.42),'leather','cloth')
cube(B,'satchel_body',(-4.04,12.69,-2.63),(-2.6,14.63,-2.16),'leather','leather')
cube(B,'satchel_flap',(-4.07,14.23,-2.76),(-2.57,14.67,-2.62),'leather_l','cloth')
cube(B,'satchel_latch',(-3.51,14.0,-2.79),(-3.20,14.31,-2.73),'gold_d','metal')
cube(B,'back_center_seam',(-.13,12.66,2.075),(.13,22.55,2.14),'navy_d','cloth')
# Thin fabric shoulders of the jacket, not a hard armor yoke.
cube(B,'back_yoke',(-3.98,22.02,2.075),(3.98,23.97,2.19),'navy_d','cloth')
cube(B,'back_yoke_seam',(-3.98,21.95,2.18),(3.98,22.12,2.23),'cobalt_d','cloth')
# Flat folded bow and three independently flexible segments per tail.
W='waistBow'
cube(W,'waist_bow_knot',(-.48,12.50,2.27),(.48,13.39,2.88),'black','cloth')
cube(W,'waist_bow_knot_fold',(-.19,12.50,2.84),(.19,13.40,2.96),'leather_l','cloth')
for side,sg in [('Right',-1),('Left',1)]:
    k='r' if sg<0 else 'l'
    def X(lo,hi):return (lo,hi) if sg>0 else (-hi,-lo)
    a,b=X(.35,2.25)
    cube(W,k+'_bow_wing',(a,12.36,2.32),(b,13.53,2.75),'navy_d','cloth',
        [0,0,-sg*9],[sg*.4,13,2.43])
    a,b=X(1.00,2.14)
    cube(W,k+'_bow_crease',(a,12.93,2.73),(b,13.08,2.80),'leather_l','cloth',
        [0,0,-sg*9],[sg*.4,13,2.43])
    parent=W
    for j,(suffix,y,dy,xc) in enumerate(zip(('Upper','Middle','Lower'),(12.83,11.02,9.21),(1.81,1.81,1.81),(.78,1.00,1.22))):
        name='bowTail'+side+suffix
        detail_bone(name,(sg*xc,y,2.90+j*.11),parent);parent=name
        a,b=X(xc-.40,xc+.40)
        cube(name,k+'_bow_tail_'+suffix,(a,y-dy-.065,2.83+j*.11),(b,y+.065,2.98+j*.11),'navy_d','seam',
            [0,0,sg*6],[sg*xc,y,2.90+j*.11])
# Close-fitting sleeve, a tiny flat shoulder cloth seam, and fabric cuff.
for side,sg in [('Right',-1),('Left',1)]:
    b='sleeveFit'+side
    k='r' if sg<0 else 'l'
    def X(lo,hi):return (lo,hi) if sg>0 else (-hi,-lo)
    def S(n,lo,hi,y1,y2,z1,z2,m,p='cloth'):
        a,c=X(lo,hi);cube(b,k+'_'+n,(a,y1,z1),(c,y2,z2),m,p)
    S('sleeve',3.92,8.08,13.83,24.035,-2.10,2.10,'navy','fabric_sleeve')
    S('shoulder_cloth',3.89,8.13,22.20,24.085,-2.15,2.15,'navy_d','cloth')
    # Stitching just at shoulder seam, no protruding plate or stacked rim.
    S('shoulder_stitch',3.88,8.14,21.98,22.17,-2.16,2.16,'cobalt_d','cloth')
    S('cuff_soft',3.88,8.12,13.78,15.38,-2.15,2.15,'ivory','cloth')
    S('cuff_stitch',3.87,8.13,15.20,15.38,-2.16,2.16,'ivory_d','cloth')
    S('cuff_button',7.10,7.38,14.10,14.41,-2.21,-2.15,'gold_d','metal')
# Six panels are thin draping fabric, 4 short hinged sections per panel.
# Side panels lean outward toward the hem; front and rear use slight depth flare.
# Solid interior of fabric remains visible on both sides. Trim is painted on the same UV surfaces.
Y=[12.20,10.10,8.00,5.90,3.85]
for side,sg in [('Right',-1),('Left',1)]:
    k='r' if sg<0 else 'l'
    def X(lo,hi):return (lo,hi) if sg>0 else (-hi,-lo)
    # Dark leggings continue to the feet (short shoes, rather than armored boots).
    a,b=X(.015,4.065)
    cube('armor'+side+'Leg',k+'_tailored_trousers',(a,1.58,-2.07),(b,12.06,2.07),'navy_d','cloth')
    for part in ('Back','Side','Front'):
        parent='armorBody'
        for j,suffix in enumerate(('Upper','Middle','Lower','Tip')):
            top,bot=Y[j],Y[j+1];dy=top-bot;f=j/4;g=(j+1)/4
            name='coat'+part+side+suffix
            if part=='Side':
                xc=4.12+1.28*f;x2=4.12+1.28*g
                pv=(sg*xc,top,0)
                detail_bone(name,pv,parent)
                theta=math.degrees(math.atan2(sg*(x2-xc),dy))
                length=math.hypot(dy,x2-xc)
                a,b=X(xc-.11,xc+.11)
                zz=2.20+.48*g
                cube(name,k+'_side_drape_'+suffix,(a,top-length-.13,-zz),(b,top+.10,zz),'navy',
                     'cloth_hem' if j==3 else 'cloth_panel',[0,0,theta],pv)
            else:
                isback=part=='Back'
                zsign=1 if isback else -1
                zc=zsign*(2.19+.45*f);z2=zsign*(2.19+.45*g)
                pv=(sg*2.16,top,zc)
                detail_bone(name,pv,parent)
                theta=math.degrees(math.atan2(-(z2-zc),dy))
                length=math.hypot(dy,z2-zc)
                zlo,zhi=zc-.105,zc+.105
                if isback:
                    a,b=X(.025,4.12+1.28*g)
                    cube(name,k+'_back_drape_'+suffix,(a,top-length-.135,zlo),(b,top+.10,zhi),'navy',
                        'cloth_hem' if j==3 else 'cloth_panel',[theta,0,0],pv)
                else:
                    edge=2.55+.52*g;outer=4.12+1.28*g
                    a,b=X(edge-.04,outer)
                    cube(name,k+'_navy_front_'+suffix,(a,top-length-.13,zlo),(b,top+.10,zhi),'navy',
                         ('cloth_front_r_hem' if sg<0 else 'cloth_front_l_hem') if j==3 else ('cloth_front_r' if sg<0 else 'cloth_front_l'),[theta,0,0],pv)
                    # The white inner skirt ends above the navy coat hem. Nearly closed middle seam.
                    if j<3:
                        a,b=X(.006,edge+.035)
                        short=0 if j!=2 else .17
                        cube(name,k+'_ivory_skirt_'+suffix,(a,top-length-.10+short,zlo+.012),(b,top+.095,zhi+.012),'ivory',
                            'ivory_hem' if j==2 else 'ivory_panel',[theta,0,0],pv)
            parent=name
# Slim flat leather shoes; trousers run all the way to the ankle.
for b,sg in [('armorRightBoot',-1),('armorLeftBoot',1)]:
    k='r' if sg<0 else 'l'
    def X(lo,hi):return (lo,hi) if sg>0 else (-hi,-lo)
    def F(n,lo,hi,y1,y2,z1,z2,m,p='leather'):
        a,c=X(lo,hi);cube(b,k+'_'+n,(a,y1,z1),(c,y2,z2),m,p)
    F('shoe_body',.012,4.10,.22,1.87,-2.30,2.10,'leather')
    F('shoe_sole',.008,4.15,.02,.28,-2.39,2.13,'black','cloth')
    F('shoe_vamp_seam',.10,4.04,1.48,1.72,-2.35,-2.30,'leather_l','cloth')
    F('shoe_strap',.15,3.91,1.33,1.86,-2.12,-1.46,'leather_l','cloth')
    F('shoe_buckle',2.90,3.44,1.65,1.92,-2.14,-1.51,'gold_d','metal')
# Per-face pixel texture atlas: face rectangles packed with 1px transparent gutters.
faces=['north','east','south','west','up','down']
def dimensions(c,face):
    x,y,z=[t-f for f,t in zip(c['from'],c['to'])]
    return (x,y) if face in ('north','south') else (z,y) if face in ('east','west') else (x,z)
slots=[]
for i,c in enumerate(C):
    c['uv']={}
    for face in faces:
        w,h=dimensions(c,face); w=max(2,math.ceil(w*3));h=max(2,math.ceil(h*3))
        slots.append((w,h,i,face))
slots.sort(key=lambda s:(-s[1],-s[0],s[2],s[3]))
def pack(size):
    x=y=1;rh=0
    for w,h,i,face in slots:
        if x+w+1>size:x=1;y+=rh+2;rh=0
        if y+h+1>size:return False
        C[i]['uv'][face]=[x,y,x+w,y+h]
        x+=w+2;rh=max(rh,h)
    return True
for SIZE in [256,512,1024]:
    if pack(SIZE):break
else:raise RuntimeError('atlas full')
im=Image.new('RGBA',(SIZE,SIZE),(0,0,0,0))
def rgba(rgb,d=0):
    return tuple(max(0,min(255,round(v+d))) for v in rgb)+(255,)
for i,c in enumerate(C):
    base=PALETTE[c['mat']];pat=c['pattern']
    for face in faces:
        x0,y0,x1,y1=c['uv'][face];w=x1-x0;h=y1-y0
        seed=int.from_bytes(hashlib.sha256((c['name']+face).encode()).digest()[:8],'little')
        rand=random.Random(seed)
        px=im.load()
        # restrained woven texture and face shading. True pixel edges + seams.
        face_offset={'up':8,'down':-14,'north':1,'south':-1,'east':-4,'west':-5}[face]
        for yy in range(h):
            for xx in range(w):
                shake=rand.choices([-5,-2,0,2,5],[1,2,5,2,1])[0]
                value=face_offset+shake
                if pat in ('cloth','panel','vest','seam','leather','cloth_panel','cloth_hem','ivory_panel','ivory_hem') or pat.startswith('cloth_front') or pat=='fabric_sleeve':
                    value+= (2 if xx%4 in (0,1) else -1)
                if pat in ('panel','vest') and w>=6:
                    if xx in (1,w-2):value-=6
                    if xx in (2,w-3):value+=4
                    if pat=='vest' and xx==w//2:value-=11
                if pat=='seam' and w>=6 and xx==w//2:value-=12
                if pat in ('edge','band','metal','leather'):
                    if yy==0:value+=12
                    if yy==h-1:value-=10
                    if xx==0:value+=4
                    if xx==w-1:value-=5
                if pat=='metal' and yy<h//2 and xx<=w//2:value+=8
                if pat=='panel' and h>=12 and yy in (h-2,h-3):value-=6
                if pat.startswith('cloth_') or pat.startswith('ivory_') or pat=='fabric_sleeve':
                    # Vertical soft fold shading, no hard horizontal edge around each segment.
                    if face in ('north','south','east','west'):
                        u=(xx+.5)/w
                        value += round(4*math.cos(u*math.pi*6)-2*math.cos(u*math.pi*2))
                        if pat=='fabric_sleeve':
                            value += round(3*math.sin(u*math.pi*5))
                    # Painted woven binding with no raised hem geometry.
                    if 'hem' in pat and face in ('north','south','east','west') and yy>=h-max(1,round(h*.18)):
                        px[x0+xx,y0+yy]=rgba(PALETTE['ivory_d' if pat.startswith('ivory') else 'cobalt'],value*.6)
                        continue
                    if pat.startswith('cloth_front') and face in ('north','south'):
                        # UV mirrored on the opposite surface: narrow blue edge at inner opening.
                        innerLeft = (pat.startswith('cloth_front_l') == (face=='north'))
                        if (xx<max(1,round(w*.08))) if innerLeft else (xx>=w-max(1,round(w*.08))):
                            px[x0+xx,y0+yy]=rgba(PALETTE['cobalt'],value*.6)
                            continue
                px[x0+xx,y0+yy]=rgba(base,value)
        # one px duplicate border prevents sampling across faces
        for xx in range(x0,x1):
            px[xx,y0-1]=px[xx,y0];px[xx,y1]=px[xx,y1-1]
        for yy in range(y0-1,y1+1):
            px[x0-1,yy]=px[x0, min(y1-1,max(y0,yy))];px[x1,yy]=px[x1-1,min(y1-1,max(y0,yy))]
im.save(TEX)
# Generic Bedrock / GeckoLib geometry. Right/left named using GeckoLib biped convention.
def r(v):return [round(float(x),4) for x in v]
def geo_cube(c):
    uv={}
    for face,p in c['uv'].items():
        x,y,X,Y=p
        if face=='down': uv[face]={'uv':[x,Y],'uv_size':[X-x,y-Y]}
        else: uv[face]={'uv':[x,y],'uv_size':[X-x,Y-y]}
    g={'origin':r(c['from']),'size':r([t-f for f,t in zip(c['from'],c['to'])]),'uv':uv}
    if any(c['rotation']):g.update({'pivot':r(c['pivot']),'rotation':r(c['rotation'])})
    return g
geobones=[]
for n,b in BONES.items():
    parent=b['parent']
    if parent.startswith('biped'):
        geobones.append({'name':parent,'pivot':b['pivot']})
    geobones.append({'name':n,'parent':parent,'pivot':b['pivot'],'cubes':[geo_cube(c) for c in b['cubes']]})
geo={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.nightfall_regalia','texture_width':SIZE,'texture_height':SIZE,'visible_bounds_width':3.5,'visible_bounds_height':2.8,'visible_bounds_offset':[0,1.25,0]},'bones':geobones}]}
GEO.write_text(json.dumps(geo,ensure_ascii=False,indent=2))
# Blockbench native Bedrock model; transform Bedrock x into Blockbench x.
def bx(v):return [-v[0],v[1],v[2]]
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'nightfall-regalia/'+s))
texture64='data:image/png;base64,'+base64.b64encode(TEX.read_bytes()).decode()
def bbmodel(name,selected):
    elems=[];outliner=[];groups={}
    for n,b in BONES.items():
        if b['slot'] not in selected: continue
        ids=[]
        for c in b['cubes']:
            u=uid(c['name']);ids.append(u)
            f,t=c['from'],c['to'];rot=c['rotation']
            # Face map under X reflection. Horizontal UV reversal retains the front/back design.
            fd={}
            for face,p in c['uv'].items():
                dest={'east':'west','west':'east'}.get(face,face)
                x,y,X,Y=p
                fd[dest]={'uv':[x,y,X,Y],'texture':0}
            e={'name':c['name'],'box_uv':False,'rescale':False,'locked':False,
               'from':r([-t[0],f[1],f[2]]),'to':r([-f[0],t[1],t[2]]),
               'autouv':0,'color':0,'origin':r(bx(c['pivot'])),
               'rotation':r([rot[0],-rot[1],-rot[2]]),'faces':fd,'type':'cube','uuid':u,'render_order':'default'}
            elems.append(e)
        parent=b['parent']
        group={'name':n,'origin':bx(b['pivot']),'rotation':[0,0,0],'color':0,'uuid':uid(n),'export':True,'isOpen':True,'children':ids}
        groups[n]=group
        if parent.startswith('biped'):
            wrapper={'name':parent,'origin':bx(b['pivot']),'rotation':[0,0,0],'color':0,'uuid':uid(parent),'export':True,'isOpen':True,'children':[group]}
            outliner.append(wrapper)
        else:
            groups[parent]['children'].append(group)
    d={'meta':{'format_version':'4.10','model_format':'bedrock','box_uv':False},'name':name,'geometry_name':'nightfall_regalia','model_identifier':'nightfall_regalia','visible_box':[3.5,2.8,1.25],
       'resolution':{'width':SIZE,'height':SIZE},'elements':elems,'outliner':outliner,
       'textures':[{'path':'nightfall_regalia.png','name':'nightfall_regalia.png','folder':'','namespace':'nightfall','id':'0','particle':False,'render_mode':'default','render_sides':'auto','frame_time':1,'frame_order_type':'loop','frame_order':'','frame_interpolate':False,'visible':True,'mode':'bitmap','saved':True,'uuid':uid('texture'),'source':texture64,'width':SIZE,'height':SIZE,'uv_width':SIZE,'uv_height':SIZE}]}
    (BB/(name+'.bbmodel')).write_text(json.dumps(d,ensure_ascii=False,indent=2))
slots_names=['helmet','chestplate','leggings','boots']
bbmodel('Nightfall_Regalia_Full',slots_names)
for slot in slots_names:bbmodel('Nightfall_Regalia_'+slot,[slot])
# Texture duplicate alongside bbmodel for explicit re-linking.
(BB/'nightfall_regalia.png').write_bytes(TEX.read_bytes())
# Fixed-keyframe test only, no in-game physics. Stored as standard animation JSON.
# Negative X on rear segments tips the lower edge backward (+Z).
def pose(t):
    q=(1-math.cos(2*math.pi*t/2.4))/2
    wave=math.sin(2*math.pi*t/2.4)
    pose={}
    for side,sgn in [('Right',-1),('Left',1)]:
        for part,up,down,roll in [('Back',-24,-7,2.5),('Side',-12,-4,2),('Front',7,2.5,1.3)]:
            for j,suffix in enumerate(('Upper','Middle','Lower','Tip')):
                lag=math.sin(2*math.pi*t/2.4-j*.56+(0 if sgn<0 else .8))
                pose['coat'+part+side+suffix]=[round((up if j==0 else down)*q+lag*(1+j*.45),4),round(sgn*q,4),round(sgn*roll*q/(1+j)+wave*.6,4)]
        for j,suffix in enumerate(('Upper','Middle','Lower')):
            pose['bowTail'+side+suffix]=[round((-27 if j==0 else -8)*q + math.sin(2*math.pi*t/2.4-j*.75)*2,4),0,round(sgn*1.5*q+wave*(1+j*.65),4)]
    return pose
times=[round(i*0.15,2) for i in range(17)]
anim_bones={}
for name in pose(0):
    anim_bones[name]={'rotation':{f'{t:.2f}':pose(t)[name] for t in times}}
anim={'format_version':'1.8.0','animations':{'animation.nightfall_regalia.coat_sway_test':{'loop':True,'animation_length':2.4,'bones':anim_bones}}}
(ROOT/'assets/nightfall/animations/nightfall_regalia.animation.json').write_text(json.dumps(anim,indent=2))
# Render data (private scratch only).
(Path(__file__).parent/'scene.json').write_text(json.dumps({'size':SIZE,'texture':str(TEX.resolve()),'cubes':C,'bones':geobones,'animation':anim}))
print(f'Created {len(C)} cubes, {len(geobones)} total bones including wrapper bones, {len(anim_bones)} animated joints, atlas {SIZE}x{SIZE}.')
