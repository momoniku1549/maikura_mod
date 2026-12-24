from pathlib import Path
from collections import Counter
import math,struct
import json
from PIL import Image
root=Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/assets/nightfall_weapons_test'
def load(n):
    data=(assets/'meshes'/n).read_bytes();magic,groups=struct.unpack_from('>II',data)
    assert magic==0x4e464d31
    offset=8;out=[]
    for _ in range(groups):
        count=struct.unpack_from('>I',data,offset)[0];offset+=4
        assert count%4==0 and 0<count<=18000
        g=[]
        for _ in range(count//4):
            block=data[offset:offset+128];offset+=128
            for v in struct.iter_unpack('>8f',block):
                assert all(math.isfinite(x) for x in v)
                assert 0<=v[3]<=1 and 0<=v[4]<=1
                assert abs(sum(x*x for x in v[5:])-1)<.001
            g.append(block)
        out.append(g)
    assert offset==len(data)
    return out
raw=load('star_dagger.nfm');regroup=load('star_dagger_resonance.nfm')
assert len(regroup)==8 and [len(g) for g in regroup]==[928,192]+[32]*6
assert Counter(b for g in raw for b in g)==Counter(b for g in regroup for b in g)
assert len(raw)==2 and sum(map(len,regroup))==1312
effects=load('crystal_fx.nfm')
assert len(effects)==8 and len(set(tuple(g) for g in effects))==8
assert sum(map(len,effects))==114
with Image.open(assets/'textures/item/crystal_fx.png') as t:
    assert t.size==(128,64) and t.mode=='RGBA' and t.getchannel('A').getextrema()==(255,255)
display=json.loads((assets/'models/item/catalyst_star.json').read_text())['display']
ordinary=json.loads((assets/'models/item/dagger.json').read_text())['display']
for context in ['firstperson_righthand','firstperson_lefthand','thirdperson_righthand','thirdperson_lefthand']:
    assert display[context]['rotation']==ordinary[context]['rotation']
    assert display[context]['translation']==ordinary[context]['translation']
    assert display[context]['scale']==([.64]*3 if context.startswith('firstperson') else [1]*3)
print('PASS: rapier-matched 1312 dagger quads; 6 gem groups; 8 crystal meshes; valid normals/UVs; opaque 128x64 atlas; ordinary dagger grip in all four hand contexts.')
