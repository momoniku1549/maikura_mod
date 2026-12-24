"""Nightfall v0.12: the exact selected asymmetric design reconstructed as a
single shared-index cloth surface, with a mirrored clasp and revised hood and a seamless
weighted side/back drape. Ring control points below are copied from the user's selected
Asymmetric_Hooded_Mantle GLB's original model generator, not from v0.9.
"""
from pathlib import Path
from collections import Counter
import json, math
import numpy as np
from PIL import Image
OUT=Path(__file__).parent.parent
# Original design, shoulder-to-ankle profile and diagonal opening.
R=[
 (24.20,[(.83,-2.69),(3.54,-2.65),(8.04,-2.55),(8.28,-.91),(8.28,2.62),(4.23,3.03),(0,3.48)]),
 (22.68,[(1.62,-2.77),(4.0,-2.75),(8.12,-2.52),(8.42,-.94),(8.35,2.60),(4.65,3.13),(0,3.5)]),
 (19.12,[(2.60,-2.85),(4.76,-2.78),(8.14,-2.55),(8.45,-.91),(8.42,2.68),(4.75,3.22),(0,3.62)]),
 (15.50,[(3.18,-2.83),(5.16,-2.72),(8.12,-2.56),(8.44,-.85),(8.36,2.80),(4.66,3.34),(0,3.76)]),
 (11.90,[(3.63,-2.9),(5.28,-2.80),(8.08,-2.58),(8.39,-.76),(8.38,2.91),(4.51,3.52),(0,3.91)]),
 (8.30,[(4.16,-3.0),(5.56,-2.90),(7.75,-2.61),(8.18,-.72),(8.22,3.12),(4.73,3.73),(0,4.13)]),
 (4.85,[(4.55,-3.15),(6.02,-3.04),(7.79,-2.72),(8.48,-.68),(8.52,3.37),(5.0,3.96),(0,4.42)]),
 (1.55,[(4.94,-3.29),(6.40,-3.18),(8.21,-2.81),(8.91,-.60),(8.96,3.58),(5.35,4.15),(0,4.60)])
]
LEFT_EDGE=[5.08,5.00,5.45,5.62,5.72,5.82,5.92,6.05]
CROSS_EDGE=[5.18,5.10,3.45,.95,-1.55,-3.35,-4.35,-4.94]
HINGE=23.20
N=[6,5,3,5,3,4]; HALF=sum(N); COLS=2*HALF+1
# Right front diagonal -> right side -> rear center -> left side -> narrow left front
CUT1=sum(N[:4]); CUT2=2*HALF-CUT1
FRONT_RIGHT=sum(N[:2]); FRONT_LEFT=2*HALF-FRONT_RIGHT
POSES={
 'Rest':dict(arm=[0,0],leg=[0,0]),
 'Walk':dict(arm=[0,0],leg=[32,-32]),
 'Sprint':dict(arm=[0,0],leg=[50,-50]),
 'WalkOpposite':dict(arm=[0,0],leg=[-32,32]),
 'SprintOpposite':dict(arm=[0,0],leg=[-50,50])
}
def smooth(t):
 t=max(0,min(1,t));return t*t*(3-2*t)
def line(pts,a,b,n):
 for i in range(n):
  t=i/n;pts.append((1-t)*np.array(a)+t*np.array(b))
def orig(y,pts,seam,sg):
 ans=[]
 for k,(x,z) in enumerate(pts):
  if k<=1:
   f=0 if k==0 else .52
   xx=seam*(1-f)+sg*pts[2][0]*f
   edgez=pts[0][1]+(-.14 if sg<0 else 0)
   zz=edgez*(1-f)+pts[2][1]*f
   ans.append((xx,y,zz))
  else:ans.append((sg*x,y,z))
 return ans
# Exact original control rings, refined by linear interpolation (no geometry smoothing).
controls=[]
for (y,pts),cross,left in zip(R,CROSS_EDGE,LEFT_EDGE):
 a=orig(y,pts,cross,-1);b=orig(y,pts,left,1)
 right=[];other=[]
 for j,n in enumerate(N):line(right,a[j],a[j+1],n);line(other,b[j],b[j+1],n)
 controls.append(np.array(right+[a[-1]]+list(reversed(other))))
assert all(len(r)==COLS for r in controls)
baseys=[r[0] for r in R]
rows=sorted(set(baseys+[HINGE]+[round(float(y),5) for top,bot in zip(baseys,baseys[1:]) for y in np.linspace(top,bot,4)[1:-1]]),reverse=True)
def row_at(y):
 for i in range(len(baseys)-1):
  if baseys[i]>=y>=baseys[i+1]:
   w=(baseys[i]-y)/(baseys[i]-baseys[i+1]);return (1-w)*controls[i]+w*controls[i+1]
 return controls[-1].copy()
REST_RINGS=[row_at(y) for y in rows]
def leg_front(y,a):
 a=math.radians(a);c,s=math.cos(a),math.sin(a)
 poly=[(12+dy*c-z*s,dy*s+z*c) for dy,z in [(0,-2.18),(0,2.18),(-12.12,2.18),(-12.12,-2.18)]]
 zs=[]
 if y<=min(h for h,_ in poly)+.65:zs.append(min(z for _,z in poly))
 for yy in [y-.65,y,y+.65]:
  for (h,z),(hh,zz) in zip(poly,poly[1:]+poly[:1]):
   if min(h,hh)<=yy<=max(h,hh):zs.extend([z,zz] if abs(h-hh)<1e-9 else [z+(zz-z)*(yy-h)/(hh-h)])
 return min(zs,default=-2.18)
# One unbroken open-front sheet. Each row/column has exactly ONE vertex:
# side/back join edges at both corners are internal shared edges, never slits.
maps=[];index=[];rear=[];uv=[];hinge_depth=[]
reference=controls[2];arc=np.concatenate(([0],np.cumsum(np.linalg.norm(np.diff(reference,axis=0),axis=1))))
u=arc/arc[-1]
anchor=row_at(HINGE)
def motion_weight(y,c,x):
 if y>=HINGE:return 0.
 # Side front-corner weight is kept near zero while alongside the arms.
 # Only the lower side/front wings follow the rear, not the opening itself.
 front=.28*smooth((12.65-y)/8.0)
 if c<=FRONT_RIGHT:
  return front*smooth(c/FRONT_RIGHT)*smooth((abs(x)-4.65)/2.50)
 if c>=FRONT_LEFT:
  return front*smooth((COLS-1-c)/(COLS-1-FRONT_LEFT))*smooth((abs(x)-4.65)/2.50)
 if c<CUT1:
  f=(anchor[c,2]-anchor[FRONT_RIGHT,2])/(anchor[CUT1,2]-anchor[FRONT_RIGHT,2])
  return front+(.83-front)*smooth(f)
 if c>CUT2:
  f=(anchor[c,2]-anchor[FRONT_LEFT,2])/(anchor[CUT2,2]-anchor[FRONT_LEFT,2])
  return front+(.83-front)*smooth(f)
 f=(c-CUT1)/(CUT2-CUT1)
 return .83+.17*smooth(min(f,1-f)*4)
for ri,y in enumerate(rows):
 m={}
 for c in range(COLS):
  i=len(maps);m[c]=i;maps.append((ri,c,'shared'))
  rear.append(round(motion_weight(y,c,float(REST_RINGS[ri][c,0])),6))
  hinge_depth.append(round(float(anchor[c,2]),6))
  uv.append([float(u[c]),(rows[0]-y)/(rows[0]-rows[-1])])
 index.append(m)
def ix(r,c,back=False):
 return index[r][c]
faces=[]
for r in range(len(rows)-1):
 for c in range(COLS-1):
  faces.append([ix(r,c),ix(r+1,c),ix(r+1,c+1),ix(r,c+1)])
# Reconstruct the original sloped shoulder fabric, shared with outer ring.
# The cap extends inward to the neck, exactly as the selected model's shoulder strips.
caps=[]; cap_cut_inner={}
for cols,sg in [(list(range(FRONT_RIGHT,CUT1+1)),-1),(list(range(CUT2,FRONT_LEFT+1)),1)]:
 inner=[]
 for c in cols:
  xx,y,z=REST_RINGS[0][c];i=len(maps)+len(caps)
  caps.append([sg*4.0,24.47,float(z)])
  inner.append(i);rear.append(0);hinge_depth.append(3.46);uv.append([float(u[c]),.016])
 for n,(c,d) in enumerate(zip(cols,cols[1:])):
  faces.append([ix(0,c,False),ix(0,d,False),inner[n+1],inner[n]])
 cap_cut_inner[sg]=inner[-1] if sg<0 else inner[0]
# Close the little shoulder/back triangles using the original shoulder_back
# contour. Reuse the cap's existing inner cut vertex; no detached strips.
for sg,start,stop,step in [(-1,CUT1,CUT1+N[4],1),(1,CUT2,CUT2-N[4],-1)]:
 prev=start;inner_prev=cap_cut_inner[sg]
 for c in range(start+step,stop+step,step):
  x,y,z=REST_RINGS[0][c]
  k=len(maps)+len(caps)
  # A small depth gap at the very end avoids a degenerate polygon under the hood.
  caps.append([sg*4.0,24.47,float(z)-.03])
  rear.append(0);hinge_depth.append(3.46);uv.append([float(u[c]),.016])
  if step>0:faces.append([ix(0,prev,True),ix(0,c,True),k,inner_prev])
  else:faces.append([ix(0,c,True),ix(0,prev,True),inner_prev,k])
  prev=c;inner_prev=k
poses={}
for name,p in POSES.items():
 rings=[a.copy() for a in REST_RINGS]
 for ri,(y,arr) in enumerate(zip(rows,rings)):
  if y>12.65 or name=='Rest':continue
  # Forward limb clearance in the portion of cloth that actually covers either leg.
  # Only a local gait crease; no jump/wind inflation and no movement of the neckline.
  depths=[leg_front(y,a) for a in p['leg']]
  for c,(x,yy,z) in enumerate(arr):
   if CUT1<=c<=CUT2:continue
   if z>=0:continue
   offsets=[]
   for sg,depth in zip((-1,1),depths):
    lo,hi=sorted([-sg*.65,sg*4.65]);dist=max(lo-x,0,x-hi)
    offsets.append(min(0,depth-.9-z)*(1-smooth(dist/2.4)))
   arr[c,2]+=min(offsets)*max(0,min(1,-z/2.6))
 poses[name]=[[round(float(t),6) for t in rings[r][c]] for r,c,_ in maps]+caps
edges=Counter(tuple(sorted((f[i],f[(i+1)%4]))) for f in faces for i in range(4))
assert max(edges.values())<=2
assert len(maps)==len(rows)*COLS
for r in range(len(rows)-1):
 for c in range(1,COLS-1):
  assert edges[tuple(sorted((ix(r,c),ix(r+1,c))))]==2
# The only mesh boundary is one continuous perimeter around neck/front/hem.
boundary=[e for e,n in edges.items() if n==1]
b_adj={}
for a,b in boundary:b_adj.setdefault(a,set()).add(b);b_adj.setdefault(b,set()).add(a)
assert all(len(v)==2 for v in b_adj.values())
b_seen={next(iter(b_adj))};b_stack=list(b_seen)
while b_stack:
 for v in b_adj[b_stack.pop()]-b_seen:b_seen.add(v);b_stack.append(v)
assert len(b_seen)==len(b_adj)
assert len(hinge_depth)==len(rear)
adj=[set() for _ in rear]
for a,b in edges:adj[a].add(b);adj[b].add(a)
seen={0};stack=[0]
while stack:
 for a in adj[stack.pop()]-seen:seen.add(a);stack.append(a)
assert len(seen)==len(rear)
# Reflect the entire approved garment across the sagittal plane.
# Gait-dependent shape keys exchange left and right leg phases; reverse winding
# to keep the same outward normals after reflection.
mirror=lambda vs:[[-v[0],v[1],v[2]] for v in vs]
switch={'Rest':'Rest','Walk':'WalkOpposite','WalkOpposite':'Walk','Sprint':'SprintOpposite','SprintOpposite':'Sprint'}
poses={name:mirror(poses[opposite]) for name,opposite in switch.items()}
faces=[list(reversed(f)) for f in faces]
# Template coordinates are kept in the editable source for traceability.
data={'format':'nightfall_cape_cloth_v4','units':'minecraft_model_pixel','coordinate':'Bedrock X,Y(up),Z(back)',
 'rows':rows,'columns':COLS,'hingeY':HINGE,'hingeZ':3.46,'hingeDepth':hinge_depth,'rear':rear,'side_join_columns':[CUT1,CUT2],'vertices':poses['Rest'],
 'faces':faces,'uv':uv,'poses':poses,'pose_parameters':POSES,
 'selected_design':'Asymmetric_Hooded_Mantle mirrored','opening_edges':{'cross':[-x for x in CROSS_EDGE],'right':[-x for x in LEFT_EDGE]}}
(OUT/'mantle_mesh.json').write_text(json.dumps(data,separators=(',',':')))
# Minecraft-sized pixels, using the actual selected model's subdued navy palette.
# Both diagonal opening edges and the bottom hem have a thin sewn blue-grey trim.
W,H=96,48
rng=np.random.default_rng(21);base=np.array([41,48,63]);palette=[-3,-1,0,1,3]
tex=np.empty((H,W,3),dtype=np.uint8)
for yy in range(H):
 for xx in range(W):
  grain=rng.choice(palette,p=[.10,.20,.40,.20,.10])
  longitudinal=[0,1,2,0,-1,-2,0,1][(xx//4)%8]
  tex[yy,xx]=np.clip(base+grain+longitudinal,0,255)
tex[-2,:]=[35,42,56];tex[-1,:]=[68,80,106]
tex[:,0]=[68,80,106];tex[:,-1]=[68,80,106]
Image.fromarray(tex).save(OUT/'mantle_weave.png')
print(f'{len(rear)} connected vertices, {len(faces)} quads, {sum(w>0 for w in rear)} weighted side and back vertices; reflected original opening/hem')
