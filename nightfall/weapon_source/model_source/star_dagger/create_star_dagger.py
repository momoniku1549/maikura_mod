"""Nightfall: Astral Condensate — original star-guard offhand dagger.
Coordinates: +Y point, grip midpoint origin, 1 unit = 1 Minecraft block.
Models are original and hand-authored from geometric profiles, not traced assets.
"""
from pathlib import Path
import json,math,struct
import numpy as np
from PIL import Image,ImageDraw,ImageFont
ROOT=Path(__file__).resolve().parent
PALETTE={
 'ivory':(221,224,231),'white':(240,241,245),'pearl':(204,208,220),
 'silver':(166,174,192),'steel_shadow':(104,115,140),'deep_silver':(71,77,97),
 'gold':(181,151,99),'gold_hi':(226,201,151),'gold_dark':(117,93,62),
 'leather':(202,203,215),'leather_shade':(159,161,181),
 'obsidian':(15,12,26),'black_violet':(21,15,37),'violet_dark':(35,24,58),
 'violet_facet':(53,35,84),'violet_high':(83,55,120),'violet_glint':(128,91,175),
 'amethyst':(149,116,208),'lilac':(205,190,237),'shadow_lilac':(132,125,164),
 'white_edge':(250,250,255),'gem_lustre':(62,46,98),
 'cream':(234,231,223),'ink':(38,39,53),'violet_faint':(102,74,145),
 'star_light':(174,150,218),
}
atlas=Image.new('RGB',(256,128),(30,29,40));rng=np.random.default_rng(521)
tiles={}
for i,(name,c) in enumerate(PALETTE.items()):
    x=(i%12)*16;y=(i//12)*16;w=h=16
    arr=np.broadcast_to(np.array(c,dtype=float),(h,w,3)).copy()
    yy,xx=np.mgrid[:h,:w]
    # Restrained pixel grain and broad highlights, not painted photorealism.
    if name in ['obsidian','black_violet','violet_dark','violet_facet','violet_high','gem_lustre']:
        a=(xx<3)*3-(xx>12)*4+rng.integers(-1,2,(h,w))
    elif name.startswith('leather'):
        a=((yy+xx//3)%6<2)*8-4+rng.integers(-2,3,(h,w))
    else:
        a=np.round(4*np.cos(xx/15*math.pi))+rng.integers(-2,3,(h,w))
    atlas.paste(Image.fromarray(np.clip(arr+a[:,:,None],0,255).astype(np.uint8)),(x,y));tiles[name]=(x,y,w,h)
# Continuous blade finish: subtle violet temper at the point, satin silver at root.
for name,base,tip,x in [
 ('blade_light',(233,236,242),(187,171,225),0),
 ('blade_mid',(199,205,218),(147,133,190),32),
 ('blade_shade',(156,166,185),(105,100,152),64),
 ('blade_edge',(242,244,249),(217,201,242),96),
 ('blade_groove',(94,99,125),(81,63,122),128)
]:
    y=64;w=24;h=64
    arr=np.zeros((h,w,3),dtype=float)
    for j in range(h):
        f=max(0,1-j/(h*.6))**1.6
        for k in range(w):
            arr[j,k]=np.array(base)*(1-f)+np.array(tip)*f+(2 if k%7==0 else 0)+rng.integers(-2,3)
    atlas.paste(Image.fromarray(np.clip(arr,0,255).astype(np.uint8)),(x,y));tiles[name]=(x,y,w,h)
# Original grip texture: angular pale leather, diamond inlaid brass, grey seam.
grip=Image.new('RGB',(32,64),(211,213,224));d=ImageDraw.Draw(grip)
for y in range(-6,66,9):
    d.line([(0,y+5),(31,y-3)],fill=(169,174,192),width=3)
    d.line([(0,y+3),(31,y-5)],fill=(234,237,243),width=1)
for cy in [16,47]:
    d.line([(16,cy-8),(22,cy),(16,cy+8),(10,cy),(16,cy-8)],fill=(136,109,72),width=2)
    d.line([(16,cy-6),(20,cy),(16,cy+6),(12,cy),(16,cy-6)],fill=(213,185,130),width=1)
    d.point((16,cy),fill=(91,65,132))
atlas.paste(grip,(192,64));tiles['grip_art']=(192,64,32,64)
# Rapier-matched blade art. Narrow, lengthwise pixel bevels, a little
# brushed steel, and an original gold engraving on the lower blade.
# Geometry is moderately angular, not extruded sprite/pixel columns.
w,h=32,64
patch=Image.new('RGB',(w,h),(207,214,230));pen=ImageDraw.Draw(patch)
for x in range(w):
    k=min(x,w-1-x)
    c=[(166,177,199),(240,243,250),(228,232,242),(211,219,233),
       (191,202,222),(181,193,213),(203,211,225),(217,222,235)][min(k,7)]
    if k>=12:c=(192,201,221) if k<14 else (178,186,209)
    pen.line((x,0,x,h-1),fill=c)
# A few low contrast tempered reflection bands.
for y in range(12):
    for x in range(3,w-3):
        q=patch.getpixel((x,y));f=(12-y)/12*.22
        patch.putpixel((x,y),tuple(round(q[i]*(1-f)+(177,162,221)[i]*f) for i in range(3)))
cx=w//2
# Fine elongated central ridge, tapered violet-dark enamel at the root.
pen.polygon([(cx,42),(cx+2,49),(cx+1,58),(cx,62),(cx-2,56),(cx-2,49)],fill=(58,46,91))
pen.line([(cx,45),(cx,57),(cx-1,59)],fill=(104,89,149))
for sign in (-1,1):
    # Two elongated split-leaf strokes speak the same material language as
    # the existing rapier's lower-blade engraving.
    for coords in [[(0,59),(5,55),(10,46),(8,39),(5,44),(3,50)],
                   [(1,54),(5,49),(6,43),(3,36),(2,43)]]:
        xy=[(cx+sign*x,y) for x,y in coords]
        pen.line(xy,fill=(122,100,74),width=2)
        pen.line(xy,fill=(199,166,112),width=1)
        pen.point(xy[3],fill=(244,218,164))
pen.polygon([(cx,35),(cx+2,38),(cx,41),(cx-2,38)],fill=(163,134,87))
pen.point((cx,38),fill=(111,79,164))
atlas.paste(patch,(160,64));tiles['blade_art']=(160,64,w,h)
# Material finishes for the guards: straight pixel trim, not full gold slabs.
patch=Image.new('RGB',(16,16),(181,189,210));pen=ImageDraw.Draw(patch)
pen.rectangle((0,0,15,15),fill=(192,198,215))
pen.rectangle((0,0,2,15),fill=(237,240,247));pen.rectangle((13,0,15,15),fill=(106,117,145))
pen.line((3,0,3,15),fill=(210,215,231));pen.line((12,0,12,15),fill=(151,161,186))
pen.line((7,2,7,13),fill=(184,153,105));pen.line((8,2,8,13),fill=(222,194,142))
atlas.paste(patch,(224,64));tiles['gilt_silver_rib']=(224,64,16,16)
atlas.save(ROOT/'Nightfall_Star_Dagger_Atlas.png')
AT=np.asarray(atlas)
faces=[];orig=[]
def tile_uv(k,u,v):
    x,y,w,h=tiles[k]
    return ((x+.5+u*(w-1))/256,(y+.5+v*(h-1))/128)
def face(part,pts,uv,em=False,hint=None,target=None):
    pts=np.asarray(pts,dtype=float);uv=np.asarray(uv,dtype=float)
    if len(pts)==3:pts=np.concatenate([pts,pts[2:3]]);uv=np.concatenate([uv,uv[2:3]])
    n=np.cross(pts[1]-pts[0],pts[2]-pts[0]);norm=np.linalg.norm(n)
    if norm<1e-11:return
    if hint is not None and np.dot(n,hint)<0:
        ids=[0,2,1,1] if np.linalg.norm(pts[2]-pts[3])<1e-10 else [0,3,2,1]
        pts=pts[ids];uv=uv[ids];n=-n
    (faces if target is None else target).append((part,pts,uv,n/norm,int(em)))
def quad(part,pts,k,em=False,hint=None,coords=None):
    coords=coords or [(0,1),(1,1),(1,0),(0,0)]
    if len(pts)==3:coords=coords[:3]
    face(part,pts,[tile_uv(k,*p) for p in coords],em,hint)
def rot(a,axis):
    c,s=math.cos(math.radians(a)),math.sin(math.radians(a))
    if axis=='x':return np.array([[1,0,0],[0,c,-s],[0,s,c]])
    if axis=='y':return np.array([[c,0,s],[0,1,0],[-s,0,c]])
    return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def ring(part,profile,cross,style,cap='silver'):
    rr=[np.asarray([(cx+x*w,y,cz+z*h) for x,z in cross]) for y,cx,w,h,cz in profile]
    total=profile[-1][0]-profile[0][0]
    for i,(a,b) in enumerate(zip(rr,rr[1:])):
        v0=(profile[i][0]-profile[0][0])/total;v1=(profile[i+1][0]-profile[0][0])/total
        for j in range(len(cross)):
            k=(j+1)%len(cross)
            mat,em=style(i,j)
            hint=(cross[j][0]+cross[k][0],0,cross[j][1]+cross[k][1])
            quad(part,[a[j],a[k],b[k],b[j]],mat,em,hint,[(0,1-v0),(1,1-v0),(1,1-v1),(0,1-v1)])
    for a,sign in [(rr[0],-1),(rr[-1],1)]:
        for j in range(1,len(a)-1):
            quad(part,[a[0],a[j],a[j+1]],cap,False,(0,sign,0))
def disc(part,center,profile,n,materials,rotation=0):
    # ring axis Z, symmetrical around facing plane; supports separate bezels.
    cx,cy,cz=center
    loops=[]
    for z,rx,ry in profile:
        loops.append(np.asarray([(cx+rx*math.cos(math.tau*j/n+rotation),cy+ry*math.sin(math.tau*j/n+rotation),cz+z) for j in range(n)]))
    for i,(a,b) in enumerate(zip(loops,loops[1:])):
        for j in range(n):
            k=(j+1)%n
            mat,em=materials(i,j)
            hint=((a[j,0]+a[k,0])/2-cx,(a[j,1]+a[k,1])/2-cy,b[j,2]-a[j,2])
            quad(part,[a[j],a[k],b[k],b[j]],mat,em,hint)
    for a,sgn,i in [(loops[0],-1,0),(loops[-1],1,len(loops)-2)]:
        mat,em=materials(i,0)
        for j in range(1,n-1):
            quad(part,[a[0],a[j],a[j+1]],mat,em,(0,0,sgn))
def plate(part,poly,z,thick,mat,bevel,em=False,inset=.75):
    pts=np.asarray(poly,dtype=float);c=pts.mean(0)
    q=c+(pts-c)*inset
    for sg in [-1,1]:
        a=np.asarray([(x,y,z+sg*thick*.38) for x,y in pts])
        b=np.asarray([(x,y,z+sg*thick) for x,y in q])
        for j in range(len(pts)):
            k=(j+1)%len(pts);dx,dy=(pts[j]+pts[k])/2-c
            quad(part,[a[j],a[k],b[k],b[j]],bevel,em,(dx,dy,sg*.65))
        for j in range(1,len(pts)-1):
            quad(part,[b[0],b[j],b[j+1]],mat,em,(0,0,sg))
    for j in range(len(pts)):
        k=(j+1)%len(pts);dx,dy=(pts[j]+pts[k])/2-c
        quad(part,[(*pts[j],z-thick*.38),(*pts[k],z-thick*.38),(*pts[k],z+thick*.38),(*pts[j],z+thick*.38)],bevel,em,(dx,dy,0))
def sweep(part,points,sections,material):
    # A smooth-looking low-poly sculpted rib, cross sections perpendicular to path.
    pp=np.asarray(points,float)
    loops=[]
    for i,(p,(w,h)) in enumerate(zip(pp,sections)):
        tan=pp[min(i+1,len(pp)-1)]-pp[max(0,i-1)]
        tan/=np.linalg.norm(tan)
        lateral=np.cross(tan,[0,0,1]);lateral/=np.linalg.norm(lateral)
        zaxis=np.cross(lateral,tan)
        loops.append(np.asarray([p+lateral*w*x+zaxis*h*z for x,z in [(1,0),(.45,.9),(-.45,.9),(-1,0),(-.45,-.9),(.45,-.9)]]))
    for i,(a,b) in enumerate(zip(loops,loops[1:])):
        for j in range(6):
            k=(j+1)%6
            hint=(a[j]+a[k]+b[j]+b[k])/4-(pp[i]+pp[i+1])/2
            m=material[j%len(material)]
            quad(part,[a[j],a[k],b[k],b[j]],m,False,hint)
    for a,i,sgn in [(loops[0],0,-1),(loops[-1],-1,1)]:
        hint=(pp[1]-pp[0])*sgn if i==0 else pp[-1]-pp[-2]
        for j in range(1,5):quad(part,[a[0],a[j],a[j+1]],material[0],False,hint)
# Chamfered solid blade: wide planar faces and a few subtle shoulders.
# Fine dye/engraving is entirely in the texture. The longer outline has
# approximately the same degree of angularity as the existing rapier.
cross=[(-1,-.23),(-.72,-1),(.72,-1),(1,-.23),(1,.23),(.72,1),(-.72,1),(-1,.23)]
prof=[(.13,0,.031,.016,0),(.225,0,.048,.020,0),(.288,0,.070,.023,0),
      (.385,0,.070,.023,0),(.407,0,.060,.021,0),(.595,0,.060,.019,0),
      (.615,0,.048,.017,0),(.733,0,.048,.016,0),(.82,0,.001,.001,0)]
mats=['blade_edge','blade_art','blade_edge','blade_shade','blade_edge','blade_art','blade_edge','blade_shade']
ring('Chamfered_White_Silver_Blade',prof,cross,lambda i,j:(mats[j],False),'silver')
# Grip: slightly tapered oval, original pale pixel wrapped material, gold bead collars.
octagon=[(math.cos(math.tau*i/8+math.pi/8),math.sin(math.tau*i/8+math.pi/8)) for i in range(8)]
def handle_style(i,j):return ('grip_art' if j in (1,5) else 'leather' if j in (0,2,4,6) else 'leather_shade',False)
ring('Ivory_Wrapped_Grip',[(-.124,0,.031,.025,0),(-.093,0,.034,.028,0),(.06,0,.032,.026,0),(.115,0,.029,.024,0)],octagon,handle_style,'silver')
for y in [-.128,.112]:
    ring('Gold_Collars',[(y-.010,0,.034,.028,0),(y-.004,0,.040,.031,0),(y+.008,0,.038,.030,0),(y+.014,0,.031,.026,0)],octagon,
         lambda i,j:(('gold_dark','gold_hi','gold')[i],False),'gold_dark')
# Two angular, shallow guard braces with clear negative space. Use the
# extant rapier-like gilded metal texture rather than separately modeled hairlines.
for side in [-1,1]:
    pts=[(side*.026,-.139,0),(side*.049,-.102,0),(side*.057,.025,0),(side*.024,.112,0)]
    sweep('Openwork_Hilt',pts,[(.007,.013),(.008,.013),(.008,.013),(.006,.012)],
          ['silver','gilt_silver_rib','white','steel_shadow','gilt_silver_rib','pearl'])
# guard base: metal neck between blade and grip.
ring('Guard_Neck',[(.093,0,.028,.024,0),(.128,0,.041,.029,0),(.179,0,.049,.029,0),(.235,0,.040,.020,0)],octagon,
     lambda i,j:(('silver','ivory','gold','steel_shadow','silver','ivory','gold','steel_shadow')[j],False),'silver')
CY=.181
# Original stellate crown: six separate tapered silver arms converging on ring.
# Long tips stagger slightly in two tiers, a recognizable sixfold star rather
# than a collection of unconnected blades. Open cutouts reduce mass.
rays=[(0,.162,.023),(45,.142,.025),(135,.142,.025),(180,.162,.023),(-135,.122,.024),(-45,.122,.024)]
for i,(ang,length,width) in enumerate(rays):
    a=math.radians(ang);u=np.array([math.cos(a),math.sin(a)]);v=np.array([-u[1],u[0]])
    cen=np.array([0,CY]);rad=lambda r,side:tuple(cen+u*r+v*side)
    # Swept faceted spear ray with angled tips. The convex petal base fits the central bezel.
    coords=[rad(.034,-width*.57),rad(.084,-width*.70),rad(length,.0),
            rad(.084,width*.70),rad(.035,width*.62)]
    plate(f'Star_Ray_{i+1}',coords,0,.024,'ivory','silver',False,.74)
    for sg in [-1,1]:
        # Narrow pale gold border in center and black-violet cut jewel at root.
        poly=[rad(.053,-width*.15),rad(.083,-width*.17),rad(length*.87,0),rad(.084,width*.15)]
        plate(f'Star_Ray_{i+1}',poly,sg*.024,.0018,'gold','gold_hi',False,.88)
        # Six dark chips (not glowing circles) surround the large jewel.
        cc=cen+u*.071
        # diamond with two long and two short points
        p=[tuple(cc+u*.012),tuple(cc+v*.0062),tuple(cc-u*.012),tuple(cc-v*.0062)]
        plate(f'Seal_Crystal_{i+1}',p,sg*.027,.004,'violet_facet','violet_glint',False,.58)
# Open inter-ray loops: three arch braces on each side, narrow polished white metal.
for side in [-1,1]:
    pts=[(side*.041,CY-.026,0),(side*.078,CY-.051,0),(side*.120,CY-.026,0),(side*.128,CY+.003,0),(side*.091,CY+.053,0),(side*.043,CY+.048,0)]
    sweep('Star_Openwork',pts,[(.006,.010),(.008,.011),(.008,.012),(.007,.011),(.006,.010),(.005,.009)],
          ['steel_shadow','white','ivory','silver','pearl','white'])
# Main central bezelled dark jewel. Facets are individually shaded; no fullbright base.
# Frame, two front/back gem surfaces, dimensional prism rather than a flat decal.
disc('Central_Silver_Bezel',(0,CY,0),
     [(-.033,.051,.051),(-.026,.059,.059),(.026,.059,.059),(.033,.051,.051)],8,
     lambda i,j:(('gold_hi' if j%3==0 else 'gold' if j%3==1 else 'gold_dark') if i!=1 else ('silver' if j%2 else 'ivory'),False),math.pi/8)
disc('Central_Black_Crystal',(0,CY,0),
     [(-.047,.024,.025),(-.040,.041,.043),(-.032,.049,.049),(.032,.049,.049),(.040,.041,.043),(.047,.024,.025)],8,
     lambda i,j:(['black_violet','violet_dark','obsidian','violet_facet','black_violet','obsidian','violet_dark','violet_facet','obsidian','black_violet','violet_high','violet_dark'][j] if i!=2 else 'obsidian',False),math.pi/8)
# Tiny sliver of purple on a single facet (only accent is emissive).
for sg in [-1,1]:
    # A pair of sculpted claws, aligned with six rays. Four thin white-gold prongs.
    for j in [1,4]:
        ang=math.tau*j/6;u=np.array([math.cos(ang),math.sin(ang)]);v=np.array([-u[1],u[0]])
        center=np.array([0,CY])
        p=[tuple(center+u*.060+v*.006),tuple(center+u*.060-v*.006),tuple(center+u*.037)]
        plate('Gem_Claws',p,sg*.038,.005,'white','gold',False,.72)
# Pommel: tapered white-silver six-sided cage and a much smaller midnight prism.
ring('Pommel_Metal',[(-.226,0,.006,.006,0),(-.207,0,.039,.030,0),(-.18,0,.042,.032,0),(-.142,0,.027,.024,0)],octagon,
     lambda i,j:(['white','silver','ivory','gold_dark','white','silver','ivory','gold_dark'][j],False),'silver')
disc('Pommel_Gem',(0,-.186,0),[(-.038,.012,.016),(-.032,.025,.028),(-.025,.029,.032),(.025,.029,.032),(.032,.025,.028),(.038,.012,.016)],8,
     lambda i,j:(['obsidian','violet_facet','black_violet','violet_dark','obsidian','violet_high','black_violet','violet_dark'][j],False),math.pi/8)
for side in [-1,1]:
    poly=[(side*.016,-.158),(side*.043,-.181),(side*.046,-.206),(side*.025,-.196),(side*.009,-.211)]
    plate('Pommel_Petals',poly,0,.019,'ivory','silver',False,.79)
# Tiny sixfold aura accent on otherwise dark central stone: only small socket
# points emit in a later custom renderer. Keep actual crystal completely dark.
# Model uses 2 material groups but only a very small emissive face area.
for sg in [-1,1]:
    for i,(ang,_,_) in enumerate(rays):
        a=math.radians(ang);u=np.array([math.cos(a),math.sin(a)]);v=np.array([-u[1],u[0]])
        c=np.array([0,CY])+u*.071
        p=[tuple(c+u*.0045),tuple(c+v*.0014),tuple(c-u*.003),tuple(c-v*.0014)]
        plate('Six_Seals_Accent',p,sg*.0311,.00055,'violet_faint','violet_dark',True,.6)
# Runtime data, shared palette + explicit UVs. Static model only.
def record(fs):
    out={}
    for name,p,uv,n,em in fs:out.setdefault(name,[]).append(dict(p=p.tolist(),uv=uv.tolist(),n=n.tolist(),em=em))
    return out
data=record(faces)
(ROOT/'star_dagger_geometry.json').write_text(json.dumps(data,separators=(',',':')))
with (ROOT/'Nightfall_Star_Dagger.nfm').open('wb') as f:
    f.write(struct.pack('>II',0x4e464d31,2))
    for em in [0,1]:
        g=[[*p,*uv,*n] for _,ps,uvs,n,e in faces if e==em for p,uv in zip(ps,uvs)]
        f.write(struct.pack('>I',len(g)));f.write(np.asarray(g,dtype='>f4').tobytes())
pts=np.concatenate([p for _,p,_,_,_ in faces])
assert np.isfinite(pts).all()
length=float(np.ptp(pts[:,1]));triangles=sum(1 if np.linalg.norm(p[2]-p[3])<1e-10 else 2 for _,p,_,_,_ in faces)
(ROOT/'model_info.json').write_text(json.dumps({'groups':list(data),'quads':len(faces),'triangles':triangles,'bounds_min':pts.min(0).tolist(),'bounds_max':pts.max(0).tolist(),'dimensions':np.ptp(pts,axis=0).tolist()},indent=2))
print('Groups',len(data),'faces',len(faces),'triangles',triangles,'dimensions',np.ptp(pts,axis=0))
# Render actual triangulated geometry (nearest pixel textures, no image generation).
def render(fs,w,h,scale,center,roll=0,angle=0,pitch=0,bg=(30,34,47),texture=AT):
    R=rot(roll,'z')@rot(pitch,'x')@rot(angle,'y')
    pic=np.zeros((h,w,3),dtype=np.uint8)
    yy,xx=np.mgrid[0:h,0:w]
    v=1-((xx-w*.5)/max(w,h))**2*1.35-((yy-h*.43)/max(w,h))**2*1.5
    pic[:]=np.clip(np.array(bg)[None,None,:]+v[:,:,None]*23,0,255).astype(np.uint8)
    zb=np.full((h,w),np.inf)
    light=np.array([-.48,.55,.83]);light/=np.linalg.norm(light)
    th,tw=texture.shape[:2]
    for _,p,uv,n,em in fs:
        q=(p-np.array(center))@R.T
        q[:,0]=q[:,0]*scale+w/2;q[:,1]=h/2-q[:,1]*scale;q[:,2]=-q[:,2]
        rn=R@n
        shade=1 if em else .60+.51*max(0,float(rn@light))
        for ids in [(0,1,2),(0,2,3)]:
            a,b,c=q[list(ids)];u=uv[list(ids)]
            x0=max(0,int(np.floor(min(a[0],b[0],c[0]))));x1=min(w-1,int(np.ceil(max(a[0],b[0],c[0]))))
            y0=max(0,int(np.floor(min(a[1],b[1],c[1]))));y1=min(h-1,int(np.ceil(max(a[1],b[1],c[1]))))
            if x0>x1 or y0>y1:continue
            den=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1])
            if abs(den)<1e-10:continue
            xx,yy=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
            f=((b[1]-c[1])*(xx-c[0])+(c[0]-b[0])*(yy-c[1]))/den
            g=((c[1]-a[1])*(xx-c[0])+(a[0]-c[0])*(yy-c[1]))/den;j=1-f-g
            depth=f*a[2]+g*b[2]+j*c[2];z=zb[y0:y1+1,x0:x1+1]
            m=(f>=-1e-7)&(g>=-1e-7)&(j>=-1e-7)&(depth<z)
            tx=np.clip(((f*u[0,0]+g*u[1,0]+j*u[2,0])*tw).astype(int),0,tw-1)
            ty=np.clip(((f*u[0,1]+g*u[1,1]+j*u[2,1])*th).astype(int),0,th-1)
            rgb=np.clip(texture[ty,tx]*shade,0,255).astype(np.uint8)
            pic[y0:y1+1,x0:x1+1][m]=rgb[m];z[m]=depth[m]
    return Image.fromarray(pic)
FONT='/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc'
BOLD='/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'
def txt(d,x,y,t,s=18,heavy=False,color=(178,184,205),anchor=None):
    d.text((x,y),t,font=ImageFont.truetype(BOLD if heavy else FONT,s,index=0),fill=color,anchor=anchor)
# Poster: angle + straight-on + detail, with actual geometry only.
canvas=Image.new('RGB',(1420,1040),(17,20,29));d=ImageDraw.Draw(canvas)
txt(d,34,18,'NIGHTFALL  /  六晶星刃',38,True,(241,239,251))
txt(d,36,77,'白銀の短剣  •  黒紫の魔力核・細かなピクセル装飾',21)
canvas.paste(render(faces,815,835,710,(0,.298,0),roll=-30,angle=12,pitch=-2),(34,124))
txt(d,51,137,'全体',19,True)
canvas.paste(render(faces,537,435,374,(0,.297,0),roll=0,angle=-5),(849,124))
txt(d,866,137,'正面',19,True)
canvas.paste(render(faces,537,380,900,(0,CY,0),roll=-12,angle=25,pitch=6),(849,579))
txt(d,866,591,'鍔・黒紫の結晶',19,True)
txt(d,35,981,'全長 約1.05ブロック  /  白銀・古金・夜晶  /  レイピア調の新規立体造形',18)
canvas.save(ROOT/'Nightfall_Star_Dagger_Preview.png')
# Side-by-side with existing rapier (same block scale, actual original model).
rap=json.loads((ROOT/'inputs/rapier.json').read_text())
s=np.array(rap['display']['thirdperson_righthand']['scale'])
for e in rap['elements']:
    a,b,c=e['from'];d,f,g=e['to']
    pp={'north':[(a,f,c),(d,f,c),(d,b,c),(a,b,c)],'south':[(d,f,g),(a,f,g),(a,b,g),(d,b,g)],
        'west':[(a,f,g),(a,f,c),(a,b,c),(a,b,g)],'east':[(d,f,c),(d,f,g),(d,b,g),(d,b,c)],
        'up':[(a,f,g),(d,f,g),(d,f,c),(a,f,c)],'down':[(a,b,c),(d,b,c),(d,b,g),(a,b,g)]}
    for k,p in pp.items():
        p=np.array(p,float)
        if 'rotation' in e:
            r=e['rotation'];o=np.asarray(r['origin']);p=(p-o)@rot(r['angle'],r['axis']).T+o
        p=(p-8)*s/16
        ff=e['faces'][k];u,v,U,V=ff['uv']
        uv=np.roll(np.array([[u,v],[U,v],[U,V],[u,V]])/16,-ff.get('rotation',0)//90,axis=0)
        norm={'north':(0,0,-1),'south':(0,0,1),'west':(-1,0,0),'east':(1,0,0),'up':(0,1,0),'down':(0,-1,0)}[k]
        if 'rotation'in e:norm=rot(r['angle'],r['axis'])@np.array(norm)
        face('Rapier',p,uv,False,norm,orig)
rt=np.array(Image.open(ROOT/'inputs/nocturne_voxel.png').convert('RGB'))
comp=Image.new('RGB',(920,930),(17,20,29));dc=ImageDraw.Draw(comp)
txt(dc,30,20,'夜と星  /  二刀一対',31,True,(241,239,251))
txt(dc,30,73,'既存レイピアと新規短剣の同一縮尺比較',18)
comp.paste(render(orig,425,730,350,(0,.64,0),angle=0,texture=rt),(30,121))
comp.paste(render(faces,425,730,350,(0,.64,0),angle=0),(465,121))
txt(dc,242,867,'夜想のレイピア',20,True,anchor='mt');txt(dc,677,867,'六晶星刃',20,True,anchor='mt')
comp.save(ROOT/'Nightfall_Star_Dagger_Pair.png')
