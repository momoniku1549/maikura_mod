"""Original Nightfall: Noir Commander outfit. Minecraft slim (3px arm) proportions.
Y up, +Z front. Coordinates authored in Minecraft model pixels; 16px = one block.
Rigid preview in neutral pose; cloth, trim, and wearable attachment groups are separate.
"""
from pathlib import Path
import json,math
from collections import defaultdict
import numpy as np
from PIL import Image,ImageDraw,ImageFont
ROOT=Path(__file__).resolve().parent
# Original charcoal military-inspired cloth palette.
COL={
 'cloth':(60,61,67),'cloth_hi':(78,79,87),'cloth_dark':(40,41,47),
 'coat':(50,51,57),'coat_hi':(69,70,77),'coat_dark':(34,35,41),
 'lining':(40,39,48),'lining_dark':(28,27,35),'lapel':(45,46,54),
 'leather':(30,31,37),'leather_hi':(65,66,74),'sole':(21,21,26),
 'metal':(128,132,145),'gold':(137,144,155),'gold_hi':(195,201,211),'gold_dark':(70,75,87),
 'gem':(76,86,106),'gem_dark':(36,43,58),'gem_hi':(140,160,192),
 'button':(119,125,136),'black':(24,25,30),'stocking':(57,56,64),'stocking_shadow':(43,42,49),
 'mannequin':(186,183,190),'mannequin_dark':(155,153,162),
 'hat':(43,44,50),'hat_top':(55,56,64),'hat_band':(33,34,40),
 'steel_blue':(78,87,105),'stitch':(80,81,89),
 'cape_fold':(36,37,43),'cape_shadow':(29,30,36),'cape_ridge':(54,55,62),
 'coat_outer':(61,61,65),'coat_outer_hi':(72,71,75),'coat_outer_shadow':(49,49,54),
 'coat_inner':(27,65,66),'coat_inner_hi':(39,84,83),'coat_edge':(87,86,89), 'coat_collar':(97,99,103),
 'trouser':(49,50,57),'trouser_hi':(65,66,74),'trouser_dark':(35,36,42)
}
TS=32;AW=256;AH=256
atlas=Image.new('RGB',(AW,AH),(35,35,42));tiles={}
rng=np.random.default_rng(7720)
for i,(name,col) in enumerate(COL.items()):
    x=(i%8)*TS;y=(i//8)*TS
    arr=np.broadcast_to(np.array(col,dtype=float),(TS,TS,3)).copy()
    yy,xx=np.mgrid[:TS,:TS]
    if name.startswith(('cloth','coat','cape','lining','stocking','trouser','hat','lapel')):
        mod=np.floor(2.8*np.cos((xx-15.5)/31*math.pi))+((xx+2*yy)%5==0)*1.6+rng.integers(-1,2,(TS,TS))
    elif name.startswith(('leather','sole')):
        mod=3*np.cos(xx/31*math.pi)+rng.integers(-1,2,(TS,TS))
    else:mod=np.zeros((TS,TS))
    atlas.paste(Image.fromarray(np.clip(arr+mod[:,:,None],0,255).astype(np.uint8)),(x,y));tiles[name]=(x,y,TS,TS)
def detail(name,base,paint):
    i=len(tiles);x=(i%8)*TS;y=(i//8)*TS
    im=Image.new('RGB',(TS,TS),COL[base]);d=ImageDraw.Draw(im);paint(d)
    atlas.paste(im,(x,y));tiles[name]=(x,y,TS,TS)
def seams(d):
    for x in (2,29):
        d.line((x,0,x,31),fill=COL['cloth_dark'])
        for y in range(1,31,5):d.point((x+1,y),fill=COL['stitch'])
def band(d):
    for x in (2,29):d.line((x,0,x,31),fill=COL['leather_hi'])
    for x in (3,28):
        for y in range(2,30,5):d.point((x,y),fill=COL['stitch'])
detail('twill_seam','cloth',seams)
detail('strap_stitch','leather',band)
def cape_cloth(d):
    # vertically varied threads, subtle broad folds, hem and narrow woven edge.
    for x in range(32):
        shift=round(4*math.cos((x-4)*math.pi/8)+2*math.sin(x*.9))
        for y in range(32):
            v=shift+((x+3*y)%7==0)*2-(y//8%2)
            d.point((x,y),tuple(c+v for c in COL['coat']))
    for x in (0,31):d.line((x,0,x,31),fill=COL['coat_dark'])
    for x in (1,30):d.line((x,0,x,31),fill=COL['cape_ridge'])
    d.rectangle((2,30,29,31),fill=COL['coat_dark'])
    d.line((2,29,29,29),fill=COL['cape_ridge'])
detail('commander_cape','coat',cape_cloth)
atlas.save(ROOT/'Noir_Commander_Atlas.png')
AT=np.asarray(atlas)
faces=[]
def tileuv(mat,u,v):
    x,y,w,h=tiles[mat];return ((x+.5+u*(w-1))/AW,(y+.5+v*(h-1))/AH)
def face(group,pts,mat,hint=None,uv=None):
    pts=np.asarray(pts,dtype=float)/16.
    if len(pts)==3:pts=np.concatenate([pts,pts[2:3]])
    uv=uv or [(0,1),(1,1),(1,0),(0,0)]
    uv=np.asarray([tileuv(mat,*q) for q in uv],dtype=float)
    n=np.cross(pts[1]-pts[0],pts[2]-pts[0]);ln=np.linalg.norm(n)
    if ln<1e-10:return
    if hint is not None and n@hint<0:
        ids=[0,2,1,1] if np.linalg.norm(pts[2]-pts[3])<1e-9 else [0,3,2,1]
        pts=pts[ids];uv=uv[ids];n=-n
    faces.append((group,pts,uv,n/ln,0,mat))
def box(g,c,sz,mat,side=None,top=None):
    x,y,z=c;dx,dy,dz=[s/2 for s in sz]
    a=x-dx;b=x+dx;lo=y-dy;hi=y+dy;f=z+dz;r=z-dz
    for pts,n,m in [
      ([(a,lo,f),(b,lo,f),(b,hi,f),(a,hi,f)],(0,0,1),mat),
      ([(b,lo,r),(a,lo,r),(a,hi,r),(b,hi,r)],(0,0,-1),mat),
      ([(a,lo,r),(a,lo,f),(a,hi,f),(a,hi,r)],(-1,0,0),side or mat),
      ([(b,lo,f),(b,lo,r),(b,hi,r),(b,hi,f)],(1,0,0),side or mat),
      ([(a,hi,f),(b,hi,f),(b,hi,r),(a,hi,r)],(0,1,0),top or mat),
      ([(a,lo,r),(b,lo,r),(b,lo,f),(a,lo,f)],(0,-1,0),side or mat)]:
        face(g,pts,m,n)
# Chamfered rectangular cross section; more Minecraft than circular anatomy.
RECT=[(-.96,1),(.96,1),(1,.96),(1,-.96),(.96,-1),(-.96,-1),(-1,-.96),(-1,.96)]
def ring(g,rows,mat,style=None,shape=RECT,cap=True):
    # rows: (y, centerX, halfWidth, halfDepth, centerZ); descending or ascending
    rr=[np.array([(cx+x*w,y,cz+z*d) for x,z in shape]) for y,cx,w,d,cz in rows]
    for k,(a,b) in enumerate(zip(rr,rr[1:])):
      for j in range(len(shape)):
        j2=(j+1)%len(shape);m=style(k,j) if style else mat
        face(g,[a[j],a[j2],b[j2],b[j]],m,(shape[j][0]+shape[j2][0],0,shape[j][1]+shape[j2][1]))
    if cap:
      for a,sg in [(rr[0],-1 if rows[1][0]>rows[0][0] else 1),(rr[-1],1 if rows[-1][0]>rows[0][0] else -1)]:
        for j in range(1,len(a)-1):face(g,[a[0],a[j],a[j+1]],mat,(0,sg,0))
def plate(g,poly,z,thick,mat,edge=None):
    # Flat broad-face polygon (convex, or triangulate by callers); +Z/front surface.
    pts=np.asarray(poly);n=len(pts)
    a=[(x,y,z+thick/2) for x,y in pts];b=[(x,y,z-thick/2) for x,y in pts]
    if n==4:
      face(g,a,mat,(0,0,1));face(g,b,mat,(0,0,-1))
    else:
      for j in range(1,n-1):
       face(g,[a[0],a[j],a[j+1]],mat,(0,0,1));face(g,[b[0],b[j],b[j+1]],mat,(0,0,-1))
    center=pts.mean(0)
    for j in range(n):
     k=(j+1)%n;mid=(pts[j]+pts[k])/2-center
     face(g,[a[j],b[j],b[k],a[k]],edge or mat,(*mid,0))
def strip(g,path,width,mat,depth=.08,side=None):
    # Linear ribbon in a front-facing or planar surface, path can vary depth.
    pts=np.asarray(path,float)
    for j,(a,b) in enumerate(zip(pts,pts[1:])):
        dx,dy,dz=b-a;ll=math.hypot(dx,dy)
        if ll<1e-6:continue
        off=np.array([-dy,ll*0+dx,0])*width/(2*ll)
        p=[a-off,b-off,b+off,a+off]
        face(g,p,mat,(0,0,1))
        if depth>0:
            q=[v-np.array([0,0,depth]) for v in p]
            face(g,q,side or mat,(0,0,-1))
            for i in range(4):
                t=(i+1)%4;face(g,[p[i],q[i],q[t],p[t]],side or mat)
def diamond(g,x,y,z,rx,ry,mat='gem',border='gold',thick=.17):
    poly=[(x,y-ry),(x+rx,y),(x,y+ry),(x-rx,y)]
    plate(g,poly,z,thick,border,'gold_dark')
    r=.73
    cen=np.array((x,y));pp=[tuple(cen+(np.array(v)-cen)*r) for v in poly]
    plate(g,pp,z+thick*.53,thick*.65,mat,'gem_dark')
    face(g,[(x-rx*.55,y,z+thick*.90),(x,y+ry*.58,z+thick*.90),(x,y,z+thick*1.02)],'gem_hi',(0,0,1))
# --- Neutral slim Minecraft body for preview only ---
box('Mannequin_Head',(0,28,0),(8,8,8),'mannequin', 'mannequin_dark')
box('Mannequin_Torso',(0,18,0),(8,12,4),'mannequin','mannequin_dark')
for s,label in [(-1,'L'),(1,'R')]:
    box('Mannequin_Arm_'+label,(s*5.5,18,0),(3,12,4),'mannequin','mannequin_dark')
    box('Mannequin_Leg_'+label,(s*2,6,0),(4,12,4),'mannequin','mannequin_dark')
# Sculpted cloth shell. Clear the vanilla jacket/sleeve overlay (0.25 px)
# while keeping a fitted waist. The lapels, flap, hardware and cuffs have depth.
ring('Body_Jacket',[(12.2,0,4.42,2.53,0),(14.5,0,4.37,2.44,0),
                   (18.5,0,4.47,2.56,0),(22.5,0,4.55,2.66,0),(24.02,0,4.32,2.43,0)],'cloth',
     lambda k,j:'cloth' if j in (0,4) else 'cloth_dark' if j in (2,6) else 'cloth_hi')
# Lower collar stands above the chest with a real opening. No solid collar box
# inside the rotating head. The two thick folded collar leaves slope outwards.
def sculpt(g,poly,depths,thickness,mat,edge):
    a=[(x,y,z) for (x,y),z in zip(poly,depths)]
    b=[(x,y,z-thickness) for x,y,z in a]
    for j in range(1,len(a)-1):
        face(g,[a[0],a[j],a[j+1]],mat,(0,0,1))
        face(g,[b[0],b[j],b[j+1]],edge,(0,0,-1))
    for j in range(len(a)):
        k=(j+1)%len(a)
        face(g,[a[j],b[j],b[k],a[k]],edge)
for s,side in [(-1,'L'),(1,'R')]:
    sculpt('Body_Stand_Collar_'+side,[(s*.48,23.94),(s*2.75,23.94),(s*3.31,22.60),(s*1.28,22.64)],
           [2.66,2.70,2.86,3.20],.41,'cloth_dark','coat_hi')
    # Folded, bevelled long lapels; visibly stand off chest, not decals.
    sculpt('Body_Lapel_'+side,[(s*1.28,22.94),(s*3.31,22.88),(s*2.93,20.87),(s*.30,18.92)],
           [3.33,2.76,2.91,3.22],.48,'lapel','cloth_hi')
    strip('Body_Lapel_Edge_'+side,[(s*1.28,22.94,3.37),(s*.30,18.92,3.26)],.18,'cloth_hi',.12,'coat_dark')
    # Pocket is a protruding pouch and a separate flap with a folded top.
    box('Body_Chest_Pocket_'+side,(s*2.87,17.84,2.65),(1.85,1.72,.62),'coat','coat_dark','coat_hi')
    sculpt('Body_Pocket_Flap_'+side,[(s*1.78,18.72),(s*3.96,18.72),(s*3.79,18.11),(s*2.84,17.96),(s*1.89,18.11)],
           [3.03,3.04,3.23,3.33,3.23],.28,'coat_hi','cloth_dark')
    diamond('Body_Pocket_Button_'+side,s*2.86,18.10,3.39,.16,.19,'gem_dark','gold',.14)
    for y in [15.35,16.73,18.28]:
        diamond('Body_Jacket_Buttons',s*.75,y,2.78,.23,.25,'gem_dark','gold',.24)
# Folded, slightly angled double-breasted overlap.
sculpt('Body_Overlap',[(.12,19.02),(.77,19.6),(1.48,14.20),(.38,14.20)],
       [2.83,2.70,2.63,2.82],.29,'coat','cloth_dark')
# Dark shoulder strap is a raised strip, running over the actual jacket.
strip('Body_Cross_Strap',[(-3.55,23.72,2.83),(-2.36,21.78,3.13),(-1.48,20.15,3.52),
                         (-.25,18.34,3.05),(1.03,16.30,3.03),(2.34,14.06,2.94)],.62,'strap_stitch',.30,'leather_hi')
diamond('Body_Collar_Clasp',0,23.53,3.05,.32,.39,'gem_dark','gold',.21)
diamond('Body_Strap_Brooch',-1.48,20.15,3.69,.37,.46,'gem','gold',.20)
# Real belt wrapping around all sides, with open rectangular hardware.
ring('Body_Belt',[(13.15,0,4.66,2.77,0),(14.36,0,4.66,2.77,0)],'leather',
     lambda k,j:'strap_stitch' if j in (0,4) else 'leather')
for x,y,w,h in [(0,14.22,1.8,.22),(0,13.31,1.8,.22),(-.79,13.76,.22,.72),(.79,13.76,.22,.72)]:
    box('Body_Belt_Buckle',(x,y,2.98),(w,h,.35),'gold','gold_dark','gold_hi')
box('Body_Buckle_Pin',(0,13.76,3.12),(.18,.86,.28),'gold_hi','gold_dark')
for x in [-3.3,2.85]:
    box('Body_Belt_Loop',(x,13.77,2.8),(.38,1.45,.40),'leather_hi','black')
# Flared short jacket tails with thick, beveled cloth edges, below belt.
for sign,side in [(-1,'L'),(1,'R')]:
    s=sign
    sculpt('Body_Jacket_Flap_'+side,[(-s*.1,13.16),(s*4.43,13.17),(s*4.77,9.86),(s*.63,9.69)],
           [2.66,2.58,2.80,2.91],.36,'coat','coat_hi')
    strip('Body_Jacket_Flap_Hem_'+side,[(s*.63,9.80,2.96),(s*4.66,9.97,2.84)],.19,'coat_hi',.12,'coat_dark')
    face('Body_Jacket_Flap_'+side,[(s*4.43,13.17,2.58),(s*4.43,13.17,-2.54),
                                   (s*4.77,9.86,-2.74),(s*4.77,9.86,2.80)],'coat_dark',(s,0,0))
    face('Body_Back_Tail',[(0,13.17,-2.54),(s*4.43,13.17,-2.54),(s*4.77,9.86,-2.74),(0,9.75,-2.74)],'coat',(0,0,-1))
# Tailored sleeves, separate voluminous fabric at the shoulders and rolled cuffs.
for s,label in [(-1,'L'),(1,'R')]:
    x=s*5.5
    ring('Arm_'+label+'_Sleeve',[(13.45,x,1.84,2.38,0),(15.60,x,1.91,2.43,0),(19.15,x,1.88,2.45,0),
                                  (22.6,x,1.98,2.54,0),(24.06,x,1.89,2.44,0)],'cloth',
         lambda k,j:'cloth' if j in (0,4) else 'cloth_dark' if j in (2,6) else 'cloth_hi')
    ring('Arm_'+label+'_Cuff',[(13.0,x,1.89,2.42,0),(13.30,x,2.02,2.55,0),
                               (14.85,x,2.02,2.55,0),(15.06,x,1.90,2.43,0)],'leather_hi')
    for y in [13.55,14.22]:
        ring('Arm_'+label+'_Cuff_Stripe',[(y,x,2.045,2.58,0),(y+.17,x,2.045,2.58,0)],'stitch')
    ring('Arm_'+label+'_Glove',[(11.96,x,1.80,2.30,0),(12.28,x,1.93,2.43,0),(13.11,x,1.91,2.43,0)],'leather')
    for k in range(3):
        box('Arm_'+label+'_Glove_Seam',(x+(k-1)*.62,12.55,2.44),(.09,.68,.10),'stitch')
    # Epaulettes and rank tabs underneath this alternative mantle are omitted.
# Fitted pants and real thigh straps, slightly raised over the outer skin layer.
for s,label in [(-1,'L'),(1,'R')]:
    x=s*2
    ring('Leg_'+label+'_Trousers',[(0,x,2.29,2.31,0),(5.55,x,2.29,2.33,0),(8.5,x,2.34,2.39,0),
                                  (12.57,x,2.35,2.43,0)],'trouser',
         lambda k,j:'trouser' if j in (0,4) else 'trouser_dark' if j in (2,6) else 'trouser_hi')
    for y in (8.32,9.95):
        ring('Leg_'+label+'_Thigh_Band',[(y,x,2.43,2.52,0),(y+.65,x,2.43,2.52,0)],'leather')
    strip('Leg_'+label+'_Harness',[(x+s*1.43,10.68,2.61),(x+s*1.54,8.47,2.60),(x+s*1.3,7.9,2.51)],.42,'strap_stitch',.25)
    box('Leg_'+label+'_Buckle',(x+s*1.43,9.02,2.72),(.69,.49,.27),'gold_dark','gold_dark','gold')
    box('Leg_'+label+'_Buckle_Inset',(x+s*1.43,9.02,2.88),(.37,.22,.09),'leather')
    # Boots with blocky raised sole, toe box, shaped ankle and thick top cuff.
    ring('Foot_'+label+'_Boot',[(.24,x,2.40,2.79,.29),(1.36,x,2.40,2.79,.29),
        (2.25,x,2.36,2.48,.06),(4.7,x,2.35,2.44,0),(6.19,x,2.40,2.49,0)],'leather',
        lambda k,j:'leather' if j in (0,1,7) else 'black')
    ring('Foot_'+label+'_Sole',[(-.045,x,2.47,2.91,.33),(.48,x,2.47,2.91,.33)],'sole')
    ring('Foot_'+label+'_Boot_Cuff',[(5.65,x,2.51,2.60,0),(6.22,x,2.51,2.60,0)],'leather_hi')
    box('Foot_'+label+'_Tongue',(x,3.96,2.54),(1.62,3.12,.32),'leather_hi','black')
    for j in range(5):
        y=2.56+j*.52;z=2.76
        for ss in (-1,1):
            box('Foot_'+label+'_Eyelets',(x+ss*.66,y,z),(.18,.18,.14),'gold_dark')
        strip('Foot_'+label+'_Laces',[(x-.60,y,z+.12),(x+.60,y+.43,z+.12)],.13,'stitch',.075)
        strip('Foot_'+label+'_Laces',[(x+.60,y,z+.135),(x-.60,y+.43,z+.135)],.13,'stitch',.075)
    strip('Foot_'+label+'_Toe_Seam',[(x-1.60,1.30,3.11),(x,1.35,3.13),(x+1.60,1.30,3.11)],.10,'leather_hi',.08)
# Loose shoulder mantle: continuous fabric with open forearms, no spare sleeves.
# The upper capelet is the same shell as the long rear drape; each lower row
# shares exact coordinates with the rear part of the hem above it.
def mirrored(h):
    a=h+[(-x,y,z) for x,y,z in reversed(h[:-1])]
    return np.asarray(a,float)
# Neck is fitted, while the cloth follows the entire upper arm to just
# above the original gauntlet cuff. Its free front edge opens over the forearm.
neck=[(-3.54,23.10,3.15),(-4.17,24.44,2.77),(-4.30,24.97,.61),
      (-4.38,24.97,-2.24),(-3.56,25.18,-4.43),(-1.91,25.20,-4.48),(0,25.20,-4.48)]
shoulder=[(-4.60,22.55,3.44),(-6.67,24.42,3.45),(-7.69,24.38,1.65),
          (-7.86,24.22,-2.35),(-5.62,23.96,-4.23),(-2.76,23.98,-4.49),(0,24.02,-4.49)]
fold=[(-5.08,21.12,3.58),(-7.39,21.20,3.53),(-8.03,20.82,1.88),
      (-8.15,21.00,-2.36),(-5.82,21.44,-4.21),(-2.87,21.34,-4.28),(0,21.39,-4.20)]
fold2=[(-4.91,19.18,3.73),(-7.53,18.94,3.72),(-8.20,18.59,2.01),
      (-8.18,19.34,-2.39),(-5.92,19.45,-4.20),(-2.91,19.55,-4.24),(0,19.55,-4.19)]
# The edge now drapes onto the lower part of the upper arm (instead of
# ending at the shoulder). The front hem is open; no closed sleeves.
edge=[(-4.94,17.31,3.83),(-7.39,16.47,3.76),(-8.18,16.12,2.18),
      (-8.12,17.16,-2.46),(-5.92,18.27,-4.20),(-2.91,18.70,-4.24),(0,18.72,-4.19)]
def asym(r,amount=1):
    out=r.copy()
    w=np.clip(np.abs(out[:,0])/8,0,1)
    out[:,1]+=(out[:,0]>0)*(-.38*w*amount)+(out[:,0]<0)*(.16*w*amount)
    return out
upper=[asym(mirrored(h),i/4) for i,h in enumerate([neck,shoulder,fold,fold2,edge])]
n=len(upper[-1]);join=2
# Keep the rear outline nearly straight. Previous cross-section at the
# waist was narrower than the shoulder; this revision removes that taper.
# All vertices at the shoulder/body connection remain exactly shared.
lower_half=[
 [(-8.10,12.85,.77),(-8.05,13.06,-2.62),(-5.91,13.10,-4.30),(-2.89,13.10,-4.36),(0,13.18,-4.26)],
 [(-8.14,7.32,.86),(-8.12,7.34,-2.64),(-5.95,7.31,-4.58),(-2.93,7.29,-4.68),(0,7.32,-4.53)],
 [(-8.24,2.42,1.15),(-8.21,2.68,-1.96),(-5.97,2.48,-4.87),(-3.00,2.40,-5.00),(0,2.74,-4.83)]
]
lower=[upper[-1][join:len(upper[-1])-join]]+[asym(mirrored(r),.55) for r in lower_half]
def inside(r):
    q=r.copy();q[:,0]*=.967;q[:,2]*=.945;q[:,1]-=.12
    return q
def shell(g,rr,top=False,bottom=False,free_bottom=0):
    inn=[inside(r) for r in rr]
    for k,(a,b) in enumerate(zip(rr,rr[1:])):
        c,d=inn[k:k+2]
        for j in range(len(a)-1):
            n=np.array([a[j,0]+a[j+1,0]+b[j,0]+b[j+1,0],0,a[j,2]+a[j+1,2]+b[j,2]+b[j+1,2]])
            mi=min(j,len(a)-2-j)
            mat='coat_outer_hi' if mi==1 else 'coat_outer'
            if g.endswith('Shoulder') and k==2:mat='coat_outer'
            face(g,[a[j],a[j+1],b[j+1],b[j]],mat,n)
            face(g,[c[j],c[j+1],d[j+1],d[j]],'coat_inner_hi' if mi==1 else 'coat_inner',-n)
        for j,sg in [(0,-1),(-1,1)]:
            face(g,[a[j],b[j],d[j],c[j]],'coat_edge',(sg,0,0))
    # Close only physical cut edges; the shoulder and lower cloth share the join.
    for i,enabled,hint in [(0,top,(0,1,0)),(-1,bottom,(0,-1,0)),(-1,free_bottom>0,(0,-1,0))]:
        if enabled:
            a,b=rr[i],inn[i]
            for j in range(len(a)-1):
                if i==-1 and free_bottom and min(j,len(a)-2-j)>=free_bottom:continue
                face(g,[a[j],a[j+1],b[j+1],b[j]],'coat_edge',hint)
shell('DrapedMantle_Shoulder',upper,top=True,free_bottom=join)
shell('DrapedMantle_Body',lower,bottom=True)
# A tailored turned-over collar sits on the neck opening. Low, open front
# leaves the military jacket and head visible. Make each side part of the upper cloth.
for sign,label in [(-1,'L'),(1,'R')]:
    ss=sign
    sculpt('DrapedMantle_Lapel_'+label,[(ss*3.55,23.12),(ss*4.25,24.39),(ss*5.48,23.66),
                                          (ss*5.00,21.55)],
           [3.37,2.91,3.12,3.46],.22,'coat_collar','coat_outer_shadow')
    # A small geometric silver brooch, from the existing Regalia motif.
    diamond('DrapedMantle_Brooch_'+label,ss*4.44,22.95,3.53,.26,.32,'gem_dark','gold',.15)
# A lightly curved silver chain across the open chest, built from small
# individual link prisms instead of a texture. It is fixed to the shoulders.
path=[(-4.44,22.95,3.60),(-3.34,22.31,3.62),(-2.18,21.95,3.62),
      (-1.12,21.76,3.68),(0,21.70,3.68),(1.12,21.76,3.68),(2.18,22.01,3.62),(3.34,22.31,3.62),(4.44,22.95,3.60)]
for a,b in zip(path,path[1:]):
    aa=np.asarray(a);bb=np.asarray(b);d=bb-aa
    count=max(1,round(np.linalg.norm(d)/.37))
    for k in range(count):
        t=(k+.5)/count;c=aa+d*t
        l=np.linalg.norm(d)/count
        u=d/max(1e-7,np.linalg.norm(d));v=np.array([-u[1],u[0],0])
        outer=[c+u*l*.37,c+v*.095,c-u*l*.37,c-v*.095]
        inner=[c+(p-c)*.47 for p in outer]
        for j in range(4):
            q=(j+1)%4
            face('DrapedMantle_Chain',[outer[j],outer[q],inner[q],inner[j]],'gold',(0,0,1))
            face('DrapedMantle_Chain',[outer[j],outer[q],outer[q]-np.array([0,0,.10]),outer[j]-np.array([0,0,.10])],'gold_dark')
# A narrow folded cuff-like border only on the free shoulder hem (not a sleeve).
for a,b in [(upper[-2],upper[-1])]:
    for edgeids in [range(0,join),range(n-1-join,n-1)]:
        for j in edgeids:
            p,q=b[j],b[j+1]
            r=p+(a[j]-p)*.15;t=q+(a[j+1]-q)*.15
            lift=np.array([0,-.012,.028])
            face('DrapedMantle_ShoulderHem',[p+lift,q+lift,t+lift,r+lift],'coat_outer_hi',(0,0,1))
# Officer cap: sharply chamfered soft crown, black visor, restrained silver trim.
# Front rises more than back. Custom row mesh for a distinct peaked silhouette.
HAT=[(-.77,1),(.77,1),(1,.72),(1,-.72),(.77,-1),(-.77,-1),(-1,-.72),(-1,.72)]
ring('Head_Cap_Band',[(31.68,0,4.14,4.18,0),(32.58,0,4.27,4.25,0)],'hat_band',
     lambda k,j:'leather_hi' if j==0 else 'hat_band',shape=RECT)
# Peaked flared cap crown with front center higher, flat top triangulated.
rings=[]
for y,w,d,frontRise in [(32.45,4.24,4.22,0),(33.36,4.85,4.45,.16),(34.23,4.15,3.91,.87),(34.66,3.02,2.94,.76)]:
    rings.append(np.array([(x*w,y+frontRise*z,z*d) for x,z in HAT]))
for i,(a,b) in enumerate(zip(rings,rings[1:])):
    for j in range(8):
        k=(j+1)%8
        face('Head_Cap_Crown',[a[j],a[k],b[k],b[j]],'hat_top' if i==2 else 'hat',(HAT[j][0]+HAT[k][0],.32,HAT[j][1]+HAT[k][1]))
a=rings[-1]
for j in range(1,7):face('Head_Cap_Crown',[a[0],a[j],a[j+1]],'hat_top',(0,1,0))
# Thin seam around band.
ring('Head_Cap_Piping',[(32.49,0,4.30,4.28,0),(32.65,0,4.34,4.31,0)],'stitch',shape=RECT,cap=False)
# Visor protrudes forwards, flattened slight arc; approximate curve with 8 faces.
vis=[(-4.11,4.10),(-3.79,5.04),(-2.56,5.76),(0,6.05),(2.56,5.76),(3.79,5.04),(4.11,4.10),(2.75,3.57),(-2.75,3.57)]
vtop=[(x,31.79-.09*max(0,z-4),z) for x,z in vis]
vbot=[(x,y-.27,z) for x,y,z in vtop]
for j in range(1,len(vis)-1):
    face('Head_Cap_Visor',[vtop[0],vtop[j],vtop[j+1]],'leather_hi',(0,1,0))
    face('Head_Cap_Visor',[vbot[0],vbot[j],vbot[j+1]],'black',(0,-1,0))
for j in range(len(vis)):
    k=(j+1)%len(vis)
    face('Head_Cap_Visor',[vtop[j],vtop[k],vbot[k],vbot[j]],'leather')
# Original geometric compass emblem, no real insignia.
diamond('Head_Cap_Emblem',0,33.37,4.46,.51,.59,'gem_dark','gold',.16)
for s in (-1,1):
    plate('Head_Cap_Emblem',[(s*.42,33.33),(s*1.38,33.60),(s*1.16,33.26),(s*.60,33.08)],4.47,.10,'gold_dark','gold_dark')
    plate('Head_Cap_Emblem',[(s*.46,33.32),(s*1.03,33.39),(s*.79,33.19)],4.56,.06,'gold','gold_dark')
# Shared cloth centerline mesh. The outer and inner shell use the same
# exact centerline vertices so collisions never resolve the two sides
# independently. The runtime rebuilds a consistent inward thickness.
inner_map={}
for r in upper+lower:
    for o,q in zip(r,inside(r)):
        inner_map[tuple(np.round(q/16,7))]=o/16
cloth_anchors=defaultdict(list)
def split_cloth(fs):
    result=[]
    for g,p,uv,n,em,m in fs:
        # The cut edge already includes a shaded binding. Avoid floating trim
        # laid over the deforming shoulder.
        if g=='DrapedMantle_ShoulderHem':continue
        if g not in ('DrapedMantle_Shoulder','DrapedMantle_Body'):
            result.append((g,p,uv,n,em,m));continue
        anchor=[];depth=[]
        for q in p:
            o=inner_map.get(tuple(np.round(q,7)))
            anchor.append(q if o is None else o)
            depth.append(0. if o is None else .20)
        anchor=np.asarray(anchor);depth=np.asarray(depth)
        def mix(a,s,t):
            return (1-s)*(1-t)*a[0]+s*(1-t)*a[1]+s*t*a[2]+(1-s)*t*a[3]
        for i in range(2):
            for j in range(2):
                corners=[(i/2,j/2),((i+1)/2,j/2),((i+1)/2,(j+1)/2),(i/2,(j+1)/2)]
                qq=np.asarray([mix(p,*c) for c in corners])
                uu=np.asarray([mix(uv,*c) for c in corners])
                aa=[mix(anchor,*c).tolist()+[float(mix(depth,*c))] for c in corners]
                nn=np.cross(qq[1]-qq[0],qq[2]-qq[0]);ll=np.linalg.norm(nn)
                if ll<1e-10:nn=n
                else:nn/=ll
                result.append((g,qq,uu,nn,em,m))
                cloth_anchors[g].append(aa)
    return result
faces=split_cloth(faces)
# Serialized geometry and part pivots.
data=defaultdict(list)
for g,p,uv,n,e,m in faces:
    assert np.isfinite(p).all() and np.isfinite(uv).all()
    entry={'p':p.tolist(),'uv':uv.tolist(),'n':n.tolist(),'em':e,'mat':m}
    if g in cloth_anchors:entry['anchor']=cloth_anchors[g][len(data[g])]
    data[g].append(entry)
(ROOT/'Noir_Commander_Geometry.json').write_text(json.dumps(data,separators=(',',':')))
pivots={'Head':[0,24,0],'Body':[0,12,0],'Arm_L':[-5.5,22,0],'Arm_R':[5.5,22,0],
        'Leg_L':[-2,12,0],'Leg_R':[2,12,0],'Foot_L':[-2,12,0],'Foot_R':[2,12,0],
        'DrapedMantle_Shoulder':[0,23.5,-2.95], 'DrapedMantle_Body':[0,19.05,-4.01]}
(ROOT/'Noir_Commander_Parts.json').write_text(json.dumps({'units':'Minecraft pixels (1 block = 16 pixels)','orientation':'+Y up; +Z front','pivots':pivots,'groups':list(data)},indent=2))
print('Groups',len(data),'faces',len(faces))
# Reuse software rasterizer on actual mesh, no illustrative substitutions.
def rot(a,axis):
    c,s=math.cos(math.radians(a)),math.sin(math.radians(a))
    if axis=='x':return np.array([[1,0,0],[0,c,-s],[0,s,c]])
    if axis=='y':return np.array([[c,0,s],[0,1,0],[-s,0,c]])
    return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def render(fs,w,h,scale,center,roll=0,angle=0,pitch=0,bg=(30,34,47),texture=AT):
    R=rot(roll,'z')@rot(pitch,'x')@rot(angle,'y')
    pic=np.zeros((h,w,3),dtype=np.uint8)
    yy,xx=np.mgrid[0:h,0:w]
    v=1-((xx-w*.5)/max(w,h))**2*1.35-((yy-h*.43)/max(w,h))**2*1.5
    pic[:]=np.clip(np.array(bg)[None,None,:]+v[:,:,None]*23,0,255).astype(np.uint8)
    zb=np.full((h,w),np.inf)
    light=np.array([-.48,.55,.83]);light/=np.linalg.norm(light)
    th,tw=texture.shape[:2]
    for _,p,uv,n,em,*_ in fs:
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

# Preview of arm-responsive cloth. Author coordinates: +Z ahead, y up.
# The weight is derived from position, not group membership, so duplicate
# shared seam vertices receive identical transforms. The long skirt hangs
# rather than rotating rigidly with the arm.
def smooth01(t):
    t=np.clip(t,0.,1.)
    return t*t*(3.-2.*t)
def sleeve_matrix(side):
    return (rot(-32,'x')@rot(-43,'z') if side<0 else rot(-18,'x')@rot(7,'z'))
def move_cloth(points):
    result=[]
    for p in points:
        x,y,z=p*16
        side=-1 if x<0 else 1
        R=sleeve_matrix(side)
        pivot=np.array([side*5.5,22.,0.])
        # Outside of the shoulder and front of upper arm follow the arm almost
        # entirely; the chest fastening/neck and center back remain anchored.
        wside=float(smooth01((abs(x)-4.35)/2.8))
        wfront=float(smooth01((z+3.55)/4.9))
        wlength=float(smooth01((y-6.5)/9.6))
        anchor=float(1-.18*smooth01((y-23.4)/1.8))
        weight=wside*wfront*wlength*anchor
        # Below the arm contact area, carry displacement rather than turning
        # the whole long garment up with the arm. This approximates gravity.
        source=np.array([x,max(16.0,y),z])
        delta=(source-pivot)@R.T+pivot-source
        result.append((np.array([x,y,z])+delta*weight)/16)
    return np.asarray(result,float)
def pose_arms(fs):
    result=[]
    for g,p,uv,n,em,m in fs:
        if g.startswith(('Arm_L_','Mannequin_Arm_L','Arm_R_','Mannequin_Arm_R')):
            side=-1 if g.startswith(('Arm_L_','Mannequin_Arm_L')) else 1
            pivot=np.array([side*5.5,22,0])/16
            R=sleeve_matrix(side)
            p=(p-pivot)@R.T+pivot;n=R@n
        elif g.startswith(('DrapedMantle_Shoulder','DrapedMantle_Body')):
            pp=move_cloth(p)
            nn=np.cross(pp[1]-pp[0],pp[2]-pp[0]);ln=np.linalg.norm(nn)
            if ln>1e-10:n=nn/ln
            p=pp
        result.append((g,p,uv,n,em,m))
    return result
# Verify the shared upper/lower edge has identical deformation.
assert np.allclose(upper[-1][join:len(upper[-1])-join],lower[0])
assert np.allclose(move_cloth(upper[-1][join:len(upper[-1])-join]/16),move_cloth(lower[0]/16))
assert max(abs(lower[1][:,0])) >= max(abs(lower[0][:,0]))-.20
# Four consistent views of the actual geometry, including the posed cloth.
canvas=Image.new('RGB',(1720,1130),(20,22,27));d=ImageDraw.Draw(canvas)
txt(d,32,20,'NOIR COMMANDER  /  腕掛けドレープ',39,True,(236,240,250))
txt(d,34,78,'腕の上に掛かる布  •  まっすぐ落ちる裾  •  深緑の裏地',21)
for label,x,angle,scale,center,ww,hh in [
    ('正面・斜め',28,25,305,(0,1.10,-.06),410,950),
    ('正面',448,0,305,(0,1.10,-.06),410,950),
    ('腕を上げた時の変形案',868,24,278,(-.10,1.10,.02),410,950),
    ('背面・斜め',1288,157,305,(0,1.10,-.12),410,950)]:
    canvas.paste(render(pose_arms(faces) if x==868 else faces,ww,hh,scale,center,angle=angle,pitch=-4,bg=(58,61,69)),(x,130))
    txt(d,x+14,145,label,20,True,(218,225,235))
txt(d,32,1095,'実際の3Dモデル  /  腕に連動する布の変形はプレビュー用',18)
canvas.save(ROOT/'Noir_Commander_DrapedMantle_v0.17_Preview.png')
# Export posed geometry separately so the raised-arm result can be inspected
# in three dimensions. The neutral model is the main authoring file.
posed_data=defaultdict(list)
for g,p,uv,n,e,m in pose_arms(faces):
    posed_data[g].append({'p':p.tolist(),'uv':uv.tolist(),'n':n.tolist(),'em':e,'mat':m})
(ROOT/'Noir_Commander_Posed_Geometry.json').write_text(json.dumps(posed_data,separators=(',',':')))
