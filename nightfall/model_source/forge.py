import math,random,json,struct,numpy as np
from math import sin,cos,pi
def rgb(h):return [int(h[i:i+2],16) for i in (0,2,4)]
def make(opened):
 global group
 r=random.Random(21);groups={}
 def part(name):
  global group
  group=groups.setdefault(name,[])
 def tri(a,b,c,col):
  group.append([*a,*b,*c,*rgb(col)])
 def quad(a,b,c,d,col,c2=None):
  tri(a,b,c,col);tri(a,c,d,c2 or col)
 def shape(ps,z,d,pal,bevel=.04):
  if sum(ps[i-1][0]*p[1]-ps[i-1][1]*p[0] for i,p in enumerate(ps))<0:ps=ps[::-1]
  cx,cy=np.mean(ps,axis=0)
  def ring(h,k):return [(x+(cx-x)*k,y+(cy-y)*k,h) for x,y in ps]
  A=ring(z-d,0);B=ring(z+d,0)
  for i in range(len(ps)):quad(A[i-1],A[i],B[i],B[i-1],pal[0])
  for s,E in [(-1,A),(1,B)]:
   F=ring(z+s*(d+.032),bevel)
   for i in range(len(ps)):
    quad(*([E[i-1],F[i-1],F[i],E[i]] if s<0 else [E[i-1],E[i],F[i],F[i-1]]),pal[2 if ps[i][1]+ps[i-1][1]>2*cy else 0])
   for i in range(2,len(ps)):tri(F[0],F[i-1] if s>0 else F[i],F[i] if s>0 else F[i-1],pal[1])
 def bar(x,X,y,Y,z,d,p):shape([(x,y),(X,y),(X,Y),(x,Y)],z,d,p,.08)
 def spindle(rings,pal,n=8):
  rows=[[(x,h*cos((i+.5)*2*pi/n),h*sin((i+.5)*2*pi/n)) for i in range(n)] for x,h in rings]
  for a,b in zip(rows,rows[1:]):
   for i in range(n):quad(a[i-1],a[i],b[i],b[i-1],pal[[2,1,1,0,0,0,1,2][i]])
  for a in (rows[0],rows[-1]):
   for i in range(2,n):tri(a[0],a[i-1] if a is rows[-1] else a[i],a[i] if a is rows[-1] else a[i-1],pal[0])
 ink=['101222','282339','59556c'];steel=['333444','888b9e','e3e8f6'];silver=['56586c','ced0db','fffaf1'];au=['763418','d88739','ffe097'];wine=['370c22','90152d','fa4352']
 gem= ['620124','c10a31','ed1643','ff3951','ff7865','ffbea0','fff0de'] if opened else ['882400','c75513','fb8722','ffb33a','ffda76','fff0bb','fffbe4']
 part('Grip')
 spindle([(-7.6,.17),(-7.15,.34),(-6.63,.27),(-3,.29),(-1.3,.32),(-.25,.32)],au)
 spindle([(-6.48,.299),(-6.26,.34),(-2.8,.34),(-2.65,.3)],ink)
 for i in range(8):
  x=-6.2+i*.45;spindle([(x,.337),(x+.07,.367),(x+.14,.337)],['141224','38344a','575067'])
 for x in [-6.65,-2.74,-1.41]:spindle([(x-.13,.335),(x-.08,.397),(x+.09,.397),(x+.14,.32)],au)
 spindle([(-8.18,.012),(-7.23,.41),(-6.83,.4),(-6.58,.26)],steel)
 for z in [-.39,.39]:shape([(-7.75,0),(-7.19,.185),(-6.94,0),(-7.19,-.185)],z,.026,wine)
 part('Quillons')
 for s in [-1,1]:
  def panel(points,z,d,p):shape([(x,s*y) for x,y in points],z,d,p)
  panel([(-2.61,.22),(-.42,.22),(-.42,2.12),(-.72,2.12),(-.89,1.58),(-1.2,1.06),(-1.86,.58)],0,.21,ink)
  for side in [-1,1]:
   panel([(-2.24,.34),(-.55,.34),(-.55,1.96),(-.78,1.57),(-1.04,1.06),(-1.63,.56)],side*.246,.014,steel)
   panel([(-1.83,.35),(-.65,.35),(-.65,1.51),(-1.02,.91)],side*.294,.012,ink)
  panel([(-.61,.02),(.26,.02),(.26,3.75),(.1,4.03),(-.51,4.03),(-.61,3.86)],0,.305,steel)
  panel([(-.33,.47),(.63,.47),(.63,2.86),(.42,3.04),(-.33,3.04)],0,.259,ink)
  panel([(-1.15,3.34),(-.48,3.34),(-.48,3.51),(-1.15,3.51)],0,.1,steel)
  panel([(-1.19,3.29),(-1.09,3.29),(-1.09,3.56),(-1.19,3.56)],0,.14,silver)
  for side in [-1,1]:
   panel([(-.42,.31),(.51,.31),(.51,2.93),(.19,3.02),(-.42,3.02)],side*.341,.016,ink)
   panel([(-.24,.38),(.17,.38),(.17,2.92),(-.08,2.92)],side*.393,.015,wine)
   panel([(.17,.49),(.57,.49),(.57,2.86),(.34,2.97),(.17,2.97)],side*.407,.017,steel)
   panel([(-.54,.56),(-.34,.59),(-.34,3.83),(-.54,3.89)],side*.389,.022,silver)
   for y in [1.21,2.62,3.66]:
    panel([(-.13,y-.08),(.025,y-.08),(.025,y+.08),(-.13,y+.08)],side*.44,.018,au)
  part('Deploy_'+str(s))
  tip=5.31 if opened else 3.95
  panel([(-.37,3.49),(.215,3.49),(.07,tip-.32),(-.19,tip)],0,.22,ink)
  for side in [-1,1]:panel([(-.21,3.55),(.045,3.55),(-.16,tip-.08)],side*.268,.019,wine if opened else steel)
  part('Quillons')
 # Separate the four arms and keep their moving end pieces independent.
 source=groups.pop('Quillons')
 for sign,key in [(1,'A'),(-1,'B')]:
  pieces=[f for f in source if sign*(f[1]+f[4]+f[7])>0]
  groups['Guard_'+key]=pieces
  ext=groups.pop('Deploy_'+str(sign))
  groups['Tip_'+key]=ext
  def orthogonal(fs):
   out=[]
   for f in fs:
    pts=[]
    for x,y,z in np.array(f[:9]).reshape(3,3):
     pts.extend([x+.012,-z,y])
    out.append(pts+f[9:])
   return out
  groups['Guard_Z'+key]=orthogonal(pieces)
  groups['Tip_Z'+key]=orthogonal(ext)
 part('Lock')
 bar(-.76,.87,-.49,.49,0,.47,ink)
 for side in [-1,1]:
  z=side*.54
  shape([(-.78,0),(-.21,-.85),(.19,-.65),(.42,0),(.19,.65),(-.21,.85)],z,.045,steel)
  bar(-.23,1.19,-.423,.423,side*.638,.053,steel)
  bar(-.12,.97,-.29,.29,side*.727,.021,ink)
  bar(.61,.82,-.207,.207,side*.787,.021,silver)
  shape([(-.57,0),(.018,-.39),(.51,0),(.018,.39)],side*.804,.036,au)
  for i in range(4):
   ring=[(-.42,0),(.02,-.282),(.385,0),(.02,.282)]
   tri((*ring[i-1],side*.88),(*ring[i],side*.88),(.018,0,side*1.04),['ffad77','aa1433','5e0924','f43849'][i])
 part('Crystal_Fan')
 def shard(a,b,w):
  x,y,z=a;X,Y,Z=b
  ring=[(x+.22*(X-x)-sin(i*pi/3)*(Y-y)*.108,y+.22*(Y-y)+w*sin(i*pi/3),z+.22*(Z-z)+w*.76*cos(i*pi/3)) for i in range(6)]
  for i in range(6):
   tri(ring[i],ring[i-1],b,gem[[6,3,1,4,2,5][i]])
   tri(ring[i-1],ring[i],a,gem[[2,1,4,2,5,3][i]])
 for x,y,z,X,Y,Z,w in [(.28,.27,0,5.8,2.67,.08,.42),(.49,-.29,.02,4.68,-1.98,-.23,.39),(.54,-.25,.18,2.5,-1.77,.48,.29),(.56,.26,.19,3.28,1.17,.64,.34),(.65,-.27,-.15,3.61,-.94,-.57,.27),(.5,.43,-.2,1.98,1.53,-.3,.19),(1.44,-.15,.09,4.07,-.99,.61,.25),(1.58,.25,-.03,4.34,1.11,-.52,.27)]:
  shard((x,y,z),(X*(1.18 if opened else 1),Y*(1.31 if opened else 1),Z),w)
 part('Blade')
 length=60 if opened else 26
 def point(t,k):
  width=np.interp(t,[0,.11,.27,.68,.93,1],[.56,.742,.59,.32,.12,.003])
  if opened:width*=1.38
  return (t*length,(-2.7*t**3 if opened else 0)+width*cos(k*pi/4),width*.63*sin(k*pi/4))
 ts=[.015,.065,.106,.158,.207,.255,.30,.353,.408,.485,.605,.735,.855,.932,.981,1]
 rows=[]
 for i,t in enumerate(ts):
  rows.append([point(t+(r.uniform(-.017,.017) if i>0 and i<13 else 0),k) for k in range(8)])
 for i,(a,b) in enumerate(zip(rows,rows[1:])):
  for k in range(8):
   n=[5,2,4,1,5,2,4,1][k]
   if i<8 or opened:
    u,v=r.randint(0,5),r.randint(1,6)
    if k in (0,4):u=5
   else:u,v=n,min(6,n+1)
   quad(a[k-1],a[k],b[k],b[k-1],gem[u],gem[v])
 part('Light_Filaments')
 for k in [0,2,4,6]:
  for i,(a,b) in enumerate(zip(rows,rows[1:])):
   def line(p,j):
    q=np.array(p[k]);m=np.array(p[(k+j)%8]);q+=(q-np.mean(p,axis=0))*.019
    return q+(m-q)*(.095 if k%4 else .17)
   quad(line(a,-1),line(a,1),line(b,1),line(b,-1),gem[6 if k%4 else 5])
 for side in [-1,1]:
  for i in range(1,7):
   a,b=rows[i],rows[i+1];k=2 if side==1 else 6
   p=np.array(a[k]);q=np.array(b[(k+(-1 if i%2 else 1))%8])
   p[2]+=side*.023;q[2]+=side*.023
   quad(p,q,q+[.12,0,0],p+[.12,0,0],gem[5])
 return groups
normal=make(False);release=make(True)
print([(n,len(v)) for n,v in normal.items()])
def glb(groups,title):
 d=dict(asset=dict(version='2.0',generator='Nightfall / Bloodcrystal 01'),scene=0,scenes=[dict(nodes=[])],nodes=[],meshes=[],accessors=[],bufferViews=[],materials=[])
 buf=bytearray()
 for m in [0,1]:
  d['materials'].append(dict(name=['Gunmetal','Luminous crystal'][m],doubleSided=True,pbrMetallicRoughness=dict(metallicFactor=[.38,0][m],roughnessFactor=[.36,.24][m]),**(dict(extensions={'KHR_materials_unlit':{}}) if m else {})))
 d['extensionsUsed']=['KHR_materials_unlit']
 def attr(arr):
  v=np.array(arr,dtype='<f4');n=len(d['bufferViews']);d['bufferViews'].append(dict(buffer=0,byteOffset=len(buf),byteLength=v.nbytes,target=34962));buf.extend(v.tobytes())
  d['accessors'].append(dict(bufferView=n,componentType=5126,count=len(v),type='VEC3',min=v.min(0).tolist(),max=v.max(0).tolist()));return n
 for name,fs in groups.items():
  vs=[];cs=[];ns=[]
  for f in fs:
   a,b,c=np.array(f[:9]).reshape(3,3);n=np.cross(b-a,c-a);n=n/np.linalg.norm(n)
   for p in (a,b,c):vs.append((p+[4.52,0,0])/20);cs.append((np.array(f[9:])/255)**2.2);ns.append(n)
  ix=len(d['nodes']);d['scenes'][0]['nodes'].append(ix);d['nodes'].append(dict(name=name,mesh=ix))
  d['meshes'].append(dict(name=name,primitives=[dict(attributes=dict(POSITION=attr(vs),NORMAL=attr(ns),COLOR_0=attr(cs)),material=int(name in ['Blade','Crystal_Fan','Light_Filaments']))]))
 d['buffers']=[dict(byteLength=len(buf))];j=json.dumps(d,separators=(',',':')).encode();j+=b' '*(-len(j)%4)
 open(title+'.glb','wb').write(struct.pack('<4s4I',b'glTF',2,28+len(j)+len(buf),len(j),0x4e4f534a)+j+struct.pack('<II',len(buf),0x004e4942)+buf)
glb(normal,'Amber');glb(release,'Crimson')
json.dump([np.round(np.array(sum(g.values(),[])),5).tolist() for g in (normal,release)],open('geo.json','w'),separators=(',',':'))
