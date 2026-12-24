import json, math, random, struct
from pathlib import Path
from PIL import Image
import numpy as np
ROOT=Path(__file__).resolve().parents[1]
AS=ROOT/'src/main/resources/assets/nightfall_weapons_test'
def write_nfm(path,groups):
    with path.open('wb') as f:
        f.write(struct.pack('>II',0x4e464d31,len(groups)))
        for g in groups:
            a=np.array(g,dtype='>f4').reshape(-1,8)
            assert len(a)%4==0 and len(a)>0 and len(a)<18000
            f.write(struct.pack('>I',len(a)));f.write(a.tobytes())
# Gem material grouping changes only render lighting; exact same positions, UVs, and normals.
data=json.loads((ROOT/'model_source/star_dagger/star_dagger_geometry.json').read_text())
groups=[[] for _ in range(8)]
for name,faces in data.items():
    for face in faces:
        group=1 if face['em'] else 0
        if name.startswith('Seal_Crystal_'):group=1+int(name.rsplit('_',1)[1])
        for p,uv in zip(face['p'],face['uv']):groups[group].append(p+uv+face['n'])
write_nfm(AS/'meshes/star_dagger_resonance.nfm',groups)
# Cool, polished crystal facets with a restrained white edge and internal
# reflections. Four equal tiles, preserving the original mesh UV layout.
# No alpha blending, extra textures or post-processing shaders.
im=Image.new('RGBA',(128,64))
def smooth(x):
    x=max(0,min(1,x))
    return x*x*(3-2*x)
for y in range(64):
    for x in range(128):
        tile=x//32;u=(x%32)/31;v=y/63
        # Coarse levels intentionally retain a Minecraft-compatible pixel feel.
        a=round(u*18)/18;b=round(v*30)/30
        if tile==3:
            # Bright center, gentle falloff toward both edges.
            q=148+106*(1-abs(2*a-1))**.65
        else:
            # Light caught along a bevel, with a broad diagonal reflection.
            base=(102,157,194)[tile]
            slope=(.56*a+.44*(1-b))
            gleam=max(0,1-abs(a-(.24+.32*b))/.26)
            edge=max(0,1-min(a,1-a)/.10)
            q=base+48*slope+35*gleam+24*edge
            if tile==1: q+=12*smooth((.65-b)/.65)
            if tile==2: q+=18*max(0,1-abs(a-.57)/.25)
        q=max(0,min(255,round(q)))
        im.putpixel((x,y),(max(0,q-3),max(0,q-1),min(255,q+7),255))
im.save(AS/'textures/item/crystal_fx.png')
meshes=[]
for k in range(8):
    rng=random.Random(20106+k)
    n=(4,5,6,5,4,6,5,3)[k]
    ang=rng.uniform(0,6.283)
    radius=[rng.uniform(.78,1.15) for _ in range(n)]
    levels=[0,.10,rng.uniform(.58,.77),1]
    skew=np.array([rng.uniform(-.13,.13),0,rng.uniform(-.13,.13)])
    rings=[]
    for j,y in enumerate(levels):
        fac=[.05,1, rng.uniform(.66,.97),0][j]
        rings.append([np.array([math.cos(ang+i*2*math.pi/n)*radius[i]*fac,y,math.sin(ang+i*2*math.pi/n)*radius[i]*fac])+skew*y for i in range(n)])
    out=[]
    def quad(p,tile):
        norm=np.cross(p[1]-p[0],p[2]-p[0])
        if np.linalg.norm(norm)<1e-8:norm=np.cross(p[1]-p[0],p[3]-p[0])
        norm/=np.linalg.norm(norm)
        # outwards side normals
        center=sum(p)/4;rad=center-np.array([skew[0]*center[1],center[1],skew[2]*center[1]])
        if norm@rad<0:p=list(reversed(p));norm=-norm
        uv=[((tile*16+.5)/64,.985),((tile*16+15.5)/64,.985),((tile*16+15.5)/64,.015),((tile*16+.5)/64,.015)]
        out.extend([list(a)+list(b)+list(norm) for a,b in zip(p,uv)])
    for i in range(n):
        j=(i+1)%n
        for row in range(3):
            quad([rings[row][i],rings[row][j],rings[row+1][j],rings[row+1][i]],(i+row+k)%3)
    meshes.append(out)
write_nfm(AS/'meshes/crystal_fx.nfm',meshes)
print('Star gem groups:',[len(x) for x in groups],'crystal prism groups:',[len(x) for x in meshes])
