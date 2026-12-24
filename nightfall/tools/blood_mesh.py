"""Build paired, matching face streams directly from the two approved GLBs."""
from pathlib import Path
import struct,json,math
def grip(name):
 # Split each bevel along alternating diagonals so the grip catches the light
 # like the blade, with a separate, cut jewel at the heel.
 colors=('882400 c75513 fb8722 ffb33a ffda76 fff0bb fffbe4' if name=='Amber' else
         '620124 92062e c10a31 ed1643 ff3951 ff7865 ffbea0').split()
 result=[]
 def facet(tri,tone):
  result.append((tri,bytes.fromhex(colors[tone]),1))
 def ring(x,r,offset):
  return [(x,r*math.cos(i*math.pi/4+offset),r*1.13*math.sin(i*math.pi/4+offset)) for i in range(8)]
 rings=[(-.183,0,0),(-.151,.023,0),(-.137,.021,.15),(-.122,.014,0),
        (-.09,.017,.25),(-.024,.0155,-.08),(.012,.015,.24),(.069,.017,0),(.087,.020,.20),
        (.0935,.017,0)]
 for j,(r,s) in enumerate(zip(rings,rings[1:])):
  a,b=ring(*r),ring(*s)
  for i in range(8):
   k=(i+1)%8
   base=(4,2,5,1,3,1,4,2)[i]
   if j==2:base=1
   if r[1]:facet([a[i],a[k],b[k]],min(6,base+(i+j)%2))
   if s[1]:facet([a[i],b[k],b[i]],max(0,base-1-(j+i)%2))
 for x,r,sign in [(.0935,.017,1)]:
  a=ring(x,r,0)
  for i in range(8):facet([(x,0,0),a[i],a[(i+1)%8]],2)
 return result

def load(name):
 b=Path('model_source/'+name+'.glb').read_bytes()
 jlen=struct.unpack_from('<I',b,12)[0];d=json.loads(b[20:20+jlen])
 def values(i):
  a=d['accessors'][i];v=d['bufferViews'][a['bufferView']]
  return [struct.unpack_from('<fff',b,28+jlen+v['byteOffset']+12*k) for k in range(a['count'])]
 result=[]
 for mesh in d['meshes']:
  p=mesh['primitives'][0];a=p['attributes']
  verts=values(a['POSITION']);cols=values(a['COLOR_0'])
  if mesh['name']=='Grip':
   result.extend(grip(name))
  # Keep the root seated in the lock and scale the blade and its highlights together.
  if mesh['name'] in ('Blade','Light_Filaments'):
   root,scale=(.2455,1.10) if name=='Amber' else (.271,.90)
   verts=[(root+(x-root)*scale,y*scale,z*scale) for x,y,z in verts]
  for i in range(0,len(verts),3):
   if mesh['name']=='Grip' and max(x for x,y,z in verts[i:i+3])<=.09601:continue
   col=bytes(round(255*c**(1/2.2)) for c in cols[i])
   result.append((verts[i:i+3],col,p['material']))
 return result
a,b=load('Amber'),load('Crimson')
assert len(a)==len(b)
out=bytearray();cnt=0;i=0
def canjoin(g,i):
 if i+1>=len(g):return False
 tri,col,m=g[i];n,c,l=g[i+1]
 return col==c and m==l and tri[0]==n[0] and tri[2]==n[1]
while i<len(a):
 join=canjoin(a,i) and canjoin(b,i)
 out+=bytes([a[i][2]])+a[i][1]+b[i][1]
 for g in (a,b):
  tri=g[i][0];q=tri+[g[i+1][0][2] if join else tri[2]]
  for x,y,z in q:out+=struct.pack('>fff',-y,x,z)
 i+=1+int(join);cnt+=1
path=Path('src/main/resources/assets/nightfall_weapons_test/meshes/bloodcrystal.nfb')
path.write_bytes(struct.pack('>II',0x42435231,cnt)+out)
print(cnt,'quads')
