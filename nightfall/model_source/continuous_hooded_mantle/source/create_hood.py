"""A low-poly, open-face sewn hood, using shared vertices and an integrated turned brim.
Coordinates are the same Minecraft model pixels as the mantle. The shape clears the
8.5-pixel hat layer; the bottom and front remain open, back covered.
"""
from pathlib import Path
import json,copy,math
from collections import Counter
import numpy as np
from PIL import Image, ImageOps
D=Path(__file__).parent; OUT=D.parent; ASSETS=OUT.parent.parent/'src/main/resources/assets/nightfall'
# The front is pushed out just above the eyes, the side opening slopes back at
# the cheek. Broad flat Minecraft-style panels, with bevels instead of strips.
front=[(-4.95,24.55,-3.0),(-5.02,27,-3.82),(-4.92,30.8,-4.73),(-4.65,32.53,-5.02),(-3.54,33.20,-5.23),(-1.12,33.53,-5.40)]
middle=[(-5.0,24.22,-1.1),(-5.05,27.0,-1.5),(-4.92,30.75,-2.0),(-4.68,32.55,-2.35),(-3.55,33.27,-2.5),(-1.12,33.65,-2.55)]
rear_mid=[(-4.85,24.17,2.6),(-4.85,27.0,2.9),(-4.85,30.75,3.1),(-4.68,32.55,3.15),(-3.55,33.10,3.20),(-1.12,33.35,3.28)]
back=[(-4.38,24.15,4.80),(-4.63,27.0,4.96),(-4.63,30.7,4.83),(-4.55,32.50,4.60),(-3.48,33.0,4.47),(-1.12,33.15,4.42)]
def arch(a): return a+[(-x,y,z) for x,y,z in reversed(a)]
# Small return under the opening; integrated into the same shell, not a second panel.
inside=[]
for i,(x,y,z) in enumerate(front):
    dx=.22 if i<4 else .07; dy=.28 if i>=3 else .04
    inside.append((x+dx,y-dy,z+.20))
rings=[arch(q) for q in [inside,front,middle,rear_mid,back]]
n=len(rings[0]); vs=[list(p) for ring in rings for p in ring]
arc=np.r_[0,np.cumsum(np.linalg.norm(np.diff(np.array(rings[1]),axis=0),axis=1))]
u=arc/arc[-1]
uv=[[round(float(a),7),v] for v in [0,.09,.34,.67,.92] for a in u]
for i,(_,y,_) in enumerate(rings[-1]):uv[4*n+i][1]=round(.69+.29*(y-24.15)/9,7)
faces=[]
for r in range(len(rings)-1):
 for c in range(n-1):faces.append([r*n+c,(r+1)*n+c,(r+1)*n+c+1,r*n+c+1])
# Split the back panel down its center to make the lower neckline follow
# the mantle's shallow convex back profile instead of bridging a straight gap.
centers=[]
for k in range(n//2):
 l=4*n+k; rr=4*n+(n-1-k)
 centers.append(len(vs))
 vs.append([(a+b)/2 for a,b in zip(vs[l],vs[rr])])
 uv.append([(a+b)/2 for a,b in zip(uv[l],uv[rr])])
for k in range(n//2-1):
 l=4*n+k; rr=4*n+(n-1-k); c=centers[k]; c1=centers[k+1]
 faces.append([l,c,c1,l+1])
 faces.append([c,rr,rr-1,c1])
# Continuous stitched collar: shares the original hood rim vertices.
# The lower ring is anchored to the body; the middle ring is skinned
# half to the head and half to the body. At the back, the hem overlaps
# the stationary upper mantle and tucks under its crest near the hinge (y=23.20).
rim=[12,24,36,48,centers[0],59,47,35,23]
anchors=[
 [-5.20,23.70,-2.80],[-5.13,23.79,-1.13],[-5.08,23.79,2.63],
 [-4.50,22.84,2.98],[0,22.84,3.36],[4.50,22.84,2.98],
 [5.08,23.79,2.63],[5.13,23.79,-1.13],[5.20,23.70,-2.80]]
headWeights=[1.0]*len(vs)
previous=rim
# Keep the first fold fully attached to the rotating head, below the
# skin's lower edge. The taper then folds *into* the upper mantle rather
# than sticking out over it. A slight overlap occludes the seam even on turns.
lowerHood=[[vs[i][0],23.48 if abs(vs[i][2])>3.1 else 23.67,vs[i][2]] for i in rim]
for t,w in [(0.0,1.0),(0.55,0.45),(1.0,0.0)]:
 ring=[]
 for i,a,low in zip(rim,anchors,lowerHood):
  ring.append(len(vs))
  vs.append([(1-t)*v+t*q for v,q in zip(low,a)])
  uv.append([uv[i][0],(1-t)*uv[i][1]+t*max(.27,uv[i][1])])
  headWeights.append(w)
 # Reverse the former boundary edge, so normals blend with the hood.
 for k in range(len(rim)-1):
  faces.append([previous[k+1],previous[k],ring[k],ring[k+1]])
 previous=ring
edges=Counter(tuple(sorted((f[i],f[(i+1)%4]))) for f in faces for i in range(4))
assert max(edges.values())==2
assert all(np.linalg.norm(np.cross(np.array(vs[q[1]])-vs[q[0]],np.array(vs[q[2]])-vs[q[0]]))>1e-5 for q in faces)
(OUT/'hood_mesh.json').write_text(json.dumps({'format':'nightfall_hood_v2','vertices':vs,'faces':faces,'uv':uv,'headWeights':headWeights},separators=(',',':')))
# Same pixel palette as the textile, a softer sewn edge. Back faces use the
# main textile area rather than a separate hard shell.
rng=np.random.default_rng(43); W,H=64,32; tex=np.empty((H,W,3),dtype=np.uint8)
for y in range(H):
 for x in range(W):
  base=np.array([42,49,64]) if y>=3 else np.array([63,73,91])
  tex[y,x]=np.clip(base+rng.choice([-3,-1,0,1,3],p=[.1,.2,.4,.2,.1]),0,255)
Image.fromarray(tex).save(OUT/'hood_weave.png')
# Mirror clasp exactly, including rotation; drop original 61 cube hood.
src= json.loads((D/'hood_clasp_scene.json').read_text())
geo=ASSETS/'geo/ankle_hooded_mantle.geo.json'
g=json.loads(geo.read_text()); bones=copy.deepcopy(src['bones']);g['minecraft:geometry'][0]['bones']=bones
for b in bones:
 if b['name']=='armorHead': b.pop('cubes',None)
 if b['name']=='armorBody':
  b['cubes']=b['cubes'][-4:] # original fastening, not original mantle panels
  for c in b['cubes']:
   c['origin'][0]=-c['origin'][0]-c['size'][0]
   c['pivot'][0]*=-1;c['rotation'][1]*=-1;c['rotation'][2]*=-1
   # Reflect the UV on the faces whose horizontal axis is X; swap side faces.
   uvmap=c['uv'];uvmap['east'],uvmap['west']=uvmap['west'],uvmap['east']
   for name in ('north','south','up','down'):
    f=uvmap[name];f['uv'][0]+=f['uv_size'][0];f['uv_size'][0]*=-1
geo.write_text(json.dumps(g,indent=2))
src['bones']=bones
src['cubes']=[c for c in src['cubes'] if c['bone']=='armorBody']
for c in src['cubes']:
 c['name']=c['name'].replace('left_shoulder','right_shoulder')
 a,b=c['from'][0],c['to'][0];c['from'][0],c['to'][0]=-b,-a
 c['pivot'][0]*=-1;c['rotation'][1]*=-1;c['rotation'][2]*=-1
 uvmap=c['uv'];uvmap['east'],uvmap['west']=uvmap['west'],uvmap['east']
 for name in ('north','south','up','down'):
  f=uvmap[name];f[0],f[2]=f[2],f[0]
(D/'hood_clasp_mirrored.json').write_text(json.dumps(src))
print(f'Hood: {len(vs)} vertices, {len(faces)} connected quads; mirrored four-cube clasp.')
