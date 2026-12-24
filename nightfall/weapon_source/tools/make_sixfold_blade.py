"""Generate the original Sixfold Blade's faceted, thin 3D mesh and pixel atlas.
Y is length in blocks; the same opaque mesh is rendered by all six entities.
The preview uses these exact triangles, UVs, texture, and normals."""
from pathlib import Path
import math, struct, json
import numpy as np
from PIL import Image,ImageDraw,ImageFont

root=Path(__file__).resolve().parents[1]
asset=root/'src/main/resources/assets/nightfall_weapons_test'
out=root.parent
# The model is NOT a copy of the reference; tapered angular silhouette, asymmetrical
# channel, original split-wing hilt and prismatic pommel.
palette={
 'edge':(40,45,62),'edge_high':(92,100,121),'spine':(25,28,42),
 'steel':(48,55,75),'steel_light':(75,84,107),'steel_shadow':(22,24,37),
 'gold':(151,121,75),'gold_dark':(90,69,44),'gold_light':(205,173,110),
 'purple':(96,45,206),'purple_high':(132,83,238),'purple_vivid':(155,119,251),
 'purple_deep':(62,28,139),'grip':(32,28,40),'silver':(132,139,163),'black':(15,18,27)}
keys=list(palette)
rng=np.random.default_rng(3104)
atlas=np.zeros((64,64,3),dtype=np.uint8)
for i,k in enumerate(keys):
 c=np.array(palette[k]);xx,yy=np.meshgrid(np.arange(16),np.arange(16))
 # Matte pixel metal, faceted crystal gradients. Every edge has tonal detail.
 if k.startswith('purple'):
  d=np.round(9*np.sin((xx/15)*math.pi)+5*np.sin((yy/15)*math.pi*2)) + rng.integers(-3,4,(16,16))
 elif k=='grip':
  d=np.where((yy+xx//4)%5<2,7,-5)+rng.integers(-2,3,(16,16))
 else:
  d=np.round(5*np.cos(xx/15*math.pi))+rng.integers(-4,5,(16,16))
  d[:,0]-=4;d[:,-1]-=2
 x=(i%4)*16;y=(i//4)*16
 atlas[y:y+16,x:x+16]=np.clip(c+d[:,:,None],0,255).astype('uint8')
texture=Image.fromarray(atlas)
(asset/'textures/entity').mkdir(exist_ok=True)
texture.save(asset/'textures/entity/sixfold_blade.png')
(asset/"models/item/summoned_blade.json").write_text(json.dumps({'parent': 'builtin/entity', 'gui_light': 'front', 'textures': {'particle': 'nightfall_weapons_test:item/summoned_blade'}, 'display': {'gui': {'rotation': [0, 15, -38], 'translation': [0, 0, 0], 'scale': [0.49, 0.49, 0.49]}, 'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.75, 0.75, 0.75]}, 'fixed': {'rotation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]}, 'thirdperson_righthand': {'rotation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]}, 'thirdperson_lefthand': {'rotation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]}, 'firstperson_righthand': {'rotation': [0, -45, 10], 'scale': [0.65, 0.65, 0.65]}, 'firstperson_lefthand': {'rotation': [0, 45, -10], 'scale': [0.65, 0.65, 0.65]}}},indent=2)+"\n")
groups=[[],[]];quads=[]
def uv(k,u,v):
 i=keys.index(k);return (((i%4)*16+.5+u*15)/64,((i//4)*16+.5+v*15)/64)
def quad(points,k,emissive=False,normal_hint=None,uvcoords=None):
 q=np.array(points,dtype=float)
 if len(q)==3:q=np.concatenate((q,q[2:3]))
 n=np.cross(q[1]-q[0],q[2]-q[0]);mag=np.linalg.norm(n)
 if mag<1e-10:return
 n/=mag
 uvs=np.array([uv(k,*p) for p in (uvcoords or [(0,1),(1,1),(1,0),(0,0)])])
 if normal_hint is not None and np.dot(n,normal_hint)<0:
  q=q[[0,3,2,1]];uvs=uvs[[0,3,2,1]];n=-n
 group=int(emissive);quads.append((q,uvs,n,group,k))
 for p,t in zip(q,uvs):groups[group].extend([*p,*t,*n])
cross=[(-1,0),(-.86,.42),(-.68,.72),(-.12,.97),(.12,1),(.68,.72),(.86,.42),(1,0),(.86,-.42),(.68,-.72),(.12,-1),(-.12,-.97),(-.68,-.72),(-.86,-.42)]
def face_fill(points,k,emissive,normal):
 # Convex ring/plate faces: pair triangles into quads, minimizing redundant vertices.
 for i in range(1,len(points)-1,2):
  q=[points[0],points[i],points[i+1]]
  if i+2<len(points):q.append(points[i+2])
  quad(q,k,emissive,normal)
def rings(profile, cross, materials, caps=True, continuous=False):
 # profile: (y, half-width, half-thickness, center x, center z)
 r=[np.array([(cx+x*w,y,cz+z*h) for x,z in cross]) for y,w,h,cx,cz in profile]
 total=profile[-1][0]-profile[0][0]
 for i,(a,b) in enumerate(zip(r,r[1:])):
  for j in range(len(cross)):
   j2=(j+1)%len(cross);ma=materials(i,j) if callable(materials) else materials[j%len(materials)]
   if isinstance(ma,str):ma=(ma,ma.startswith('purple'))
   x,z=np.mean([cross[j],cross[j2]],axis=0)
   v0=(profile[i][0]-profile[0][0])/total if continuous else 0
   v1=(profile[i+1][0]-profile[0][0])/total if continuous else 1
   quad([a[j],a[j2],b[j2],b[j]],*ma,normal_hint=(x,0,z),uvcoords=[(0,1-v0),(1,1-v0),(1,1-v1),(0,1-v1)])
 if caps:
  for a,sign,j in [(r[0],-1,0),(r[-1],1,len(profile)-2)]:
   material=materials(j,0) if callable(materials) else materials[0]
   if isinstance(material,str):material=(material,material.startswith('purple'))
   face_fill(a,*material,(0,sign,0))
def profile(*p):return [(y,w,h,0,0) for y,w,h in p]
# Main blade: a very thin cutting edge and a broad violet crystal channel.
# Distinct shape — one broad violet channel, flanking black steel spine.
blade_material=['edge','edge_high','purple_high','purple_vivid','spine','steel_light','edge','edge','steel_light','spine','purple_vivid','purple','edge_high','edge']
def blade_mat(i,j):
 if i==0:
  return ['steel','gold_dark','steel_light','gold','steel','edge_high','edge','edge','edge_high','steel','gold','steel_light','gold_dark','steel'][j],False
 k=blade_material[j]
 return k,k.startswith('purple')
rings(profile((-.305,.062,.030),(-.218,.102,.035),(-.120,.088,.031),(.18,.079,.027),(.53,.066,.022),(.755,.042,.015),(.905,.001,.001)),cross,blade_mat,True,True)
# Faceted dark-gold root sheath, taper and notch; separate from luminous channel.
octagon=[(math.cos(i*math.tau/8),math.sin(i*math.tau/8)) for i in range(8)]
rings(profile((-.358,.075,.044),(-.303,.089,.050),(-.246,.083,.047),(-.201,.051,.034)),octagon,['steel','steel_light','gold','gold_dark','steel_shadow','steel','gold','gold_dark'])
# Octagonal narrow grip, subtle wrap texture and bronze rings.
rings(profile((-.70,.031,.030),(-.655,.036,.034),(-.452,.035,.031),(-.397,.042,.037)),octagon,['grip','grip','steel_shadow','grip','grip','grip','steel_shadow','grip'])
for y in [-.66,-.58,-.50,-.43]:
 rings(profile((y-.008,.036,.034),(y+.006,.039,.037),(y+.013,.035,.033)),octagon,['gold_dark','gold','gold_light','gold','gold_dark','gold','gold_light','gold'],False)
# Faceted collars and violet inset pommel: no overlarge cylinders.
rings(profile((-.735,.035,.034),(-.707,.059,.046),(-.670,.042,.037)),octagon,['steel','gold','steel','gold','steel','gold','steel','gold'])
rings(profile((-.848,.022,.022),(-.802,.058,.038),(-.745,.046,.043),(-.714,.028,.028)),octagon,['steel_shadow','steel_light','gold','steel','steel_shadow','steel_light','gold','steel'])
rings(profile((-.922,.001,.001),(-.865,.025,.023),(-.835,.034,.029)),octagon,['spine','edge','edge_high','steel','spine','edge','edge_high','steel'])
# Bevelled convex polygons: angular swept wing guard, no FF14 asset geometry.
def plate(poly,thick,k,bevel,zc=0):
 pts=np.asarray(poly,dtype=float);center=pts.mean(axis=0)
 # inset face bevel, relatively fine so the silhouette stays thin
 inner=center+(pts-center)*.79
 for sign in [-1,1]:
  larger=np.array([(x,y,zc+sign*thick*.44) for x,y in pts])
  smaller=np.array([(x,y,zc+sign*thick) for x,y in inner])
  for i in range(len(pts)):
   j=(i+1)%len(pts)
   hx,hy=(pts[i]+pts[j])/2-center
   quad([larger[i],larger[j],smaller[j],smaller[i]],bevel,bevel.startswith('purple'),(hx,hy,sign*.65))
  face_fill(smaller,k,k.startswith('purple'),(0,0,sign))
 for i in range(len(pts)):
  j=(i+1)%len(pts);x,y=(pts[i]+pts[j])/2-center
  quad([(*pts[i],zc-thick*.44),(*pts[j],zc-thick*.44),(*pts[j],zc+thick*.44),(*pts[i],zc+thick*.44)],bevel,bevel.startswith('purple'),(x,y,0))
for side in [-1,1]:
 # Both fins extend out & backwards; separate shorter forward prongs create a split guard.
 plate([(side*x,y) for x,y in [(.045,-.30),(.10,-.315),(.209,-.456),(.113,-.417),(.063,-.395),(.043,-.368)]],.036,'steel','steel_light')
 plate([(side*x,y) for x,y in [(.065,-.326),(.104,-.338),(.176,-.426),(.105,-.386)]],.041,'gold_dark','gold',0)
 plate([(side*x,y) for x,y in [(.057,-.31),(.103,-.254),(.164,-.199),(.131,-.287),(.087,-.33)]],.026,'spine','steel_light')
 # Narrow raised brass key along the leading prong, with tip bevel.
 plate([(side*x,y) for x,y in [(.08,-.295),(.112,-.255),(.144,-.224),(.11,-.277)]],.029,'gold','gold_dark')
# Inlays: gold kite mount, a bright faceted violet gem on both broad faces.
for sign in [-1,1]:
 plate([(0,-.22),(.045,-.332),(0,-.412),(-.045,-.332)],.010,'gold','gold_dark',sign*.052)
 plate([(0,-.270),(.025,-.333),(0,-.382),(-.025,-.333)],.013,'purple_vivid','purple_deep',sign*.060)
 plate([(0,-.751),(.033,-.786),(0,-.826),(-.033,-.786)],.008,'purple_high','gold',sign*.040)
 # Angular gold engravings on the root, in a motif distinct from reference.
 for x in [-.047,.047]:
  plate([(x,-.245),(x+.008,-.212),(x+.014,-.25),(x+.006,-.268)],.003,'gold_light','gold_dark',sign*.042)
# Cached byte stream, exactly the same NFM format as catalyst.
path=asset/'meshes/sixfold_blade.nfm'
with path.open('wb') as f:
 f.write(struct.pack('>II',0x4e464d31,2))
 for group in groups:
  f.write(struct.pack('>I',len(group)//8));f.write(struct.pack('>%sf'%len(group),*group))
# Editable Blender-compatible copy of the exact in-game mesh; no external dependency.
model_dir=root/'model_source';model_dir.mkdir(exist_ok=True)
texture.save(model_dir/'sixfold_blade_atlas.png')
(model_dir/'sixfold_blade.mtl').write_text("""newmtl Metal
Kd 1 1 1
Ka .25 .25 .25
map_Kd sixfold_blade_atlas.png
newmtl Crystal
Kd 1 1 1
Ke .5 .5 .5
map_Kd sixfold_blade_atlas.png
""")
with (model_dir/'sixfold_blade.obj').open('w') as f:
 f.write("# Original Sixfold Blade, scale in Minecraft blocks, +Y tip.\nmtllib sixfold_blade.mtl\n")
 offset=1
 for group in [0,1]:
  f.write("usemtl "+("Metal" if group==0 else "Crystal")+"\n")
  for q,uvs,n,g,k in quads:
   if g!=group:continue
   ids=[i for i in range(4) if not any(np.linalg.norm(q[i]-q[j])<1e-9 for j in range(i))]
   for i in ids:
    f.write("v %.7f %.7f %.7f\n"%tuple(q[i]))
    f.write("vt %.7f %.7f\n"%(uvs[i][0],1-uvs[i][1]))
    f.write("vn %.7f %.7f %.7f\n"%tuple(n))
   f.write("f "+" ".join(f"{j}/{j}/{j}" for j in range(offset,offset+len(ids)))+"\n")
   offset+=len(ids)
# Basic geometry validation.
pts=np.concatenate([q for q,*_ in quads])
print('quads',len(quads),'vertices',[len(g)//8 for g in groups],'bounds',pts.min(axis=0),pts.max(axis=0))
assert all(len(g)//8%4==0 for g in groups)
assert np.isfinite(pts).all() and np.ptp(pts[:,2])<.17
# All mesh surfaces share one low-res atlas. Export editable neutral GLB too only if desired,
# exact binary + generator are already the mod's model source.
def render(w,h,roll=0,pitch=0,scale=465,center=(0,0,0),background=(25,29,42)):
 c,s=math.cos(roll),math.sin(roll)
 # Camera: horizontal sword, model +Y points right.
 ry=np.array([[c,0,s],[0,1,0],[-s,0,c]])
 cp,sp=math.cos(pitch),math.sin(pitch);rx=np.array([[1,0,0],[0,cp,-sp],[0,sp,cp]])
 R=rx@ry
 # Horizontal coords = model y; screen height = model rotated x.
 screen=np.array([[0,1,0],[1,0,0],[0,0,-1]])@R
 pic=np.zeros((h,w,3),dtype=np.uint8)
 yy=np.linspace(0,1,h)[:,None,None];base=np.array(background)
 pic[:]=np.clip(base[None,None,:]+(1-yy)*12,0,255)
 zb=np.full((h,w),np.inf)
 light=np.array([-.4,.46,.79]);light=light/np.linalg.norm(light)
 for q,uvs,n,em,k in quads:
  v=(q-np.array(center))@screen.T
  v[:,0]=v[:,0]*scale+w/2;v[:,1]=v[:,1]*scale+h/2
  normal=R@n
  shade=1.0 if em else .56+.44*max(0,float(normal@light))
  for ids in [(0,1,2),(0,2,3)]:
   a,b,c=v[list(ids)];u=uvs[list(ids)]
   x0=max(0,int(np.floor(min(a[0],b[0],c[0]))));x1=min(w-1,int(np.ceil(max(a[0],b[0],c[0]))))
   y0=max(0,int(np.floor(min(a[1],b[1],c[1]))));y1=min(h-1,int(np.ceil(max(a[1],b[1],c[1]))))
   if x0>x1 or y0>y1:continue
   den=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1])
   if abs(den)<1e-9:continue
   xx,yy=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
   f=((b[1]-c[1])*(xx-c[0])+(c[0]-b[0])*(yy-c[1]))/den
   g=((c[1]-a[1])*(xx-c[0])+(a[0]-c[0])*(yy-c[1]))/den;j=1-f-g
   depth=f*a[2]+g*b[2]+j*c[2];z=zb[y0:y1+1,x0:x1+1]
   m=(f>=-1e-8)&(g>=-1e-8)&(j>=-1e-8)&(depth<z)
   tx=np.clip(((f*u[0,0]+g*u[1,0]+j*u[2,0])*64).astype(int),0,63)
   ty=np.clip(((f*u[0,1]+g*u[1,1]+j*u[2,1])*64).astype(int),0,63)
   rgb=np.clip(atlas[ty,tx]*shade,0,255).astype(np.uint8)
   pic[y0:y1+1,x0:x1+1][m]=rgb[m];z[m]=depth[m]
 return Image.fromarray(pic)
canvas=Image.new('RGB',(1120,735),(17,20,31));d=ImageDraw.Draw(canvas)
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf';bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def label(x,y,txt,size=16,heavy=False,color=(163,165,188)):
 d.text((x,y),txt,font=ImageFont.truetype(bold if heavy else font,size),fill=color)
label(36,24,'NIGHTFALL  /  SIXFOLD BLADE',30,True,(240,235,254))
label(37,66,'Original in-game mesh  •  violet crystal / black steel / antique gold',17)
canvas.paste(render(1048,264,scale=535),(36,101))
label(52,113,'01   Face',16,True)
canvas.paste(render(670,283,math.radians(34),math.radians(-6),scale=345),(36,391))
label(52,403,'02   Three-quarter',16,True)
canvas.paste(render(358,283,math.radians(24),math.radians(-5),scale=570,center=(0,-.53,0)),(726,391))
label(742,403,'03   Hilt detail',16,True)
label(37,697,f'{len(quads)} quads  /  64 × 64 atlas  /  actual model geometry; not a game screenshot',15)
canvas.save(out/'Nightfall_Sixfold_Blade_preview.png')
