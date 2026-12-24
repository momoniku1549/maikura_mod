"""Run after blood_mesh.py. OBJ in Resharped carry coordinates, with a flat palette atlas."""
from pathlib import Path
import math,struct
from PIL import Image
base=Path('src/main/resources/assets/nightfall_weapons_test')
out=base/'model'
out.mkdir(exist_ok=True)
blade=[]; damaged=[]; fragment=[]; glow=[]
for rec in struct.iter_unpack('>7B24f',(base/'meshes/bloodcrystal.nfb').read_bytes()[8:]):
    pts=[]
    for j in range(19,31,3):
        x,y,z=rec[j:j+3]
        pts.append((-34-(y-.226)*(96 if y>.226 else 177), -x*95,-z*95))
    for tri in [pts[:3],[pts[0],pts[2],pts[3]]]:
        if len(set(tri))<3:continue
        face=(tri,tuple(rec[4:7]))
        blade.append(face)
        (damaged if sum(v[0] for v in tri)/3>-110 else fragment).append(face)
        if rec[0]:glow.append(face)
def icon(faces):
    return [([(-(x+130)*.376-y*.376,-(x+130)*.376+y*.376,-z*.53) for x,y,z in tri],c) for tri,c in faces]
groups={'blade':blade,'blade_damaged':damaged,'blade_fragment':fragment,'item_blade':icon(blade),'item_damaged':icon(damaged),'item_bladens':icon(blade),'blade_luminous':glow}
vertices={}; palette={}; lines=[]
for name,faces in groups.items():
    lines.append('g '+name)
    for tri,c in faces:
        t=palette.setdefault(c,len(palette)+1)
        ids=[vertices.setdefault(tuple(round(v,6) for v in pt),len(vertices)+1) for pt in tri]
        assert len(set(ids))==3
        lines.append('f '+' '.join(f'{k}/{t}' for k in ids))
tex=Image.new('RGB',(256,256))
assert len(palette)<=1024
with (out/'crimson.obj').open('w') as f:
    for pt in vertices:f.write('v %.6f %.6f %.6f\n'%pt)
    for c,n in palette.items():
        x,y=(n-1)%32*8,(n-1)//32*8
        tex.paste(c,(x,y,x+8,y+8))
        f.write('vt %.7f %.7f\n'%((x+4)/256,1-(y+4)/256))
    f.write('\n'.join(lines)+'\n')
tex.save(out/'crimson.png')
print(len(vertices),len(palette),len(lines))
