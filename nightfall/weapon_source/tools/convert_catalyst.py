"""Offline conversion of the validated GLB mesh to cached quad streams.
No runtime GLB loader or third-party library; preserve position, normal, UV.
Pair triangles along a shared edge, preserving the original diagonal.
For unpaired triangles the final corner is duplicated to fit MC's QUADS mode.
"""
import json, math, struct, io
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parents[1]
src=root/'model_source/Nightfall_Floating_Catalyst_v0.5.glb'
a=root/'src/main/resources/assets/nightfall_weapons_test'
data=src.read_bytes()
assert data[:4]==b'glTF'
n=struct.unpack_from('<I',data,12)[0]
doc=json.loads(data[20:20+n]); raw=data[28+n:]
def view(n):
 v=doc['bufferViews'][n];return raw[v.get('byteOffset',0):v.get('byteOffset',0)+v['byteLength']]
def acc(n):
 p=doc['accessors'][n];v=doc['bufferViews'][p['bufferView']]
 c={'SCALAR':1,'VEC2':2,'VEC3':3}[p['type']]
 fmt='<'+{5126:'f',5123:'H',5125:'I'}[p['componentType']]*c
 s=struct.calcsize(fmt);buf=view(p['bufferView']);start=p.get('byteOffset',0);step=v.get('byteStride',s)
 return [struct.unpack_from(fmt,buf,start+i*step) for i in range(p['count'])]
def pair(tris):
 # Pair only oppositely directed common edges. Draw order of triangles is
 # identical to the source even if a quad is nonplanar.
 edges={}
 for i,t in enumerate(tris):
    for k in range(3):edges.setdefault((t[k],t[(k+1)%3]),[]).append(i)
 done=set()
 for i,t in enumerate(tris):
    if i in done:continue
    done.add(i)
    for k in range(3):
      x,y,z=t[k],t[(k+1)%3],t[(k+2)%3]
      opts=edges.get((y,x),[])
      mate=next((j for j in opts if j not in done and len(set(tris[j])-set(t))==1),None)
      if mate is None:continue
      other=next(x for x in tris[mate] if x not in t)
      done.add(mate)
      # Triangle A (x,y,z), B (y,x,other). Diagonal x--y.
      yield (x,other,y,z)
      break
    else:yield (t[0],t[1],t[2],t[2])
tex=a/'textures/item'
for i in doc['images']:
 im=Image.open(io.BytesIO(view(i['bufferView']))).convert('RGB')
 if 'Atlas' in i['name']:im.save(tex/'catalyst_atlas.png')
 if 'Emissive' in i['name']:
    mask=im.convert('RGBA')
    # Core and pendant are fullbright in the main pass. Retain only the
    # purple engraving tile on the metal for a small masked second pass.
    for y in range(im.height):
      for x in range(im.width):
        rgb=im.getpixel((x,y))
        mask.putpixel((x,y),(*rgb,255 if 0<=x<64 and 192<=y<256 and max(rgb)>0 else 0))
    mask.save(tex/'catalyst_runes.png')
# Mesh 0=core, 1=housing, 2=pendant, 3..8=independent chips, all positions in Y-up
# and normalized by renderer (.20 world/model units).
streams=[]
names=['Core / Violet','Housing / Metal','Housing / Violet']+[f'Shard_{j:02d} / Violet' for j in range(6)]
nodes={n['name']:n for n in doc['nodes']}
for i,name in enumerate(names):
 m=doc['meshes'][nodes[name]['mesh']]
 p=m['primitives'][0];s=p['attributes']
 pos,norm,uv=[acc(s[k]) for k in ('POSITION','NORMAL','TEXCOORD_0')]
 ids=[x[0] for x in acc(p['indices'])]
 tris=[tuple(ids[k:k+3]) for k in range(0,len(ids),3)]
 quads=list(pair(tris))
 # Exact multiset of oriented source triangles including baked UV seams.
 from collections import Counter
 def canon(t):return min(tuple(t[k:]+t[:k]) for k in range(3))
 rebuilt=[]
 for q in quads:
    for t in [(q[0],q[1],q[2]),(q[0],q[2],q[3])]:
      if len(set(t))==3:rebuilt.append(canon(t))
 assert Counter(rebuilt)==Counter(map(canon,tris))
 data=[(*pos[j],*uv[j],*norm[j]) for q in quads for j in q]
 streams.append(data)
 print(i,m['name'],len(tris),'triangles',len(quads),'render quads')
 if i==1:
    glow=[]
    for quad in quads:
      if all(0<=uv[j][0]<.25 and .75<=uv[j][1]<=1 for j in quad):
        # Tiny surface offset (local coordinates) avoids z fighting.
        for j in quad:
          glow.append((*(x+n*.0015 for x,n in zip(pos[j],norm[j])),*uv[j],*norm[j]))
    runes=glow
streams.append(runes)
print('rune overlay quads',len(runes)//4)
assert runes and len(streams)==10
out=a/'meshes/catalyst.nfm';out.parent.mkdir(parents=True,exist_ok=True)
with out.open('wb') as f:
 f.write(b'NFM1'+struct.pack('>I',len(streams)))
 for stream in streams:
    assert len(stream)%4==0 and all(math.isfinite(v) for q in stream for v in q)
    f.write(struct.pack('>I',len(stream)))
    for v in stream:f.write(struct.pack('>8f',*v))
print(out,len(out.read_bytes()))
