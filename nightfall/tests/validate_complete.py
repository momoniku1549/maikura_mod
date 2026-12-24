from pathlib import Path
import zipfile,tomllib,io,json
from PIL import Image
root=Path(__file__).resolve().parents[1]
jar=root/'build/libs/nightfall-0.24.0.jar'
old=root.parent.parent
with zipfile.ZipFile(jar) as current, zipfile.ZipFile(old/'weapons_release_v19/nightfall-weapons-test-0.19.0.jar') as weapons, zipfile.ZipFile(old/'regalia_release_v22/nightfall-0.22.0.jar') as armor:
    assert current.testzip() is None
    names=set(current.namelist())
    info=tomllib.loads(current.read('META-INF/mods.toml').decode())
    assert {m['modId'] for m in info['mods']}=={'nightfall','nightfall_weapons_test'}
    assert all(m['version']=='0.24.0' for m in info['mods'])
    # All original weapon assets, damage tags, recipes, registrations, and resource paths preserved exactly.
    for n in weapons.namelist():
        if not n.endswith('/') and n.startswith(('assets/','data/')):
            assert n in names, n
            if n.startswith('assets/nightfall_weapons_test/lang/'):
                assert all(json.loads(current.read(n))[k]==v for k,v in json.loads(weapons.read(n)).items())
            else: assert weapons.read(n)==current.read(n), n
    for n in armor.namelist():
        if not n.endswith('/') and n.startswith(('assets/','data/')):
            assert n in names and armor.read(n)==current.read(n),n
    for n in ['com/nightfall/weapons/NightfallWeaponsTest.class','com/nightfall/regalia/NightfallRegalia.class',
              'com/nightfall/regalia/client/CommanderSpiritModel.class','com/nightfall/regalia/client/CommanderClient$SpiritRenderer.class']:
        assert n in names,n
    assert 'nightfall_weapons_test:void_magic' in json.loads(current.read('data/minecraft/tags/damage_type/bypasses_cooldown.json'))['values']
    for role in ('sword','archer','guard'):
        path='assets/nightfall/textures/entity/commander_spirit_'+role
        tex=Image.open(io.BytesIO(current.read(path+'.png'))).convert('RGBA')
        glow=Image.open(io.BytesIO(current.read(path+'_eyes.png'))).convert('RGBA')
        assert tex.size==glow.size==(128,128)
        lit=0
        for a,b in zip(tex.getdata(),glow.getdata()):
            if b[3]:
                lit+=1
                assert a[3]==255 and a[:3]==b[:3]
        assert 0<lit<1500
        print(role,lit,'emissive pixels; original fullbright mask')
    print('PASS: single JAR, both prior mod IDs, original armor/weapon resources and recipes, all prior damage tags, role textures and geometry classes')
