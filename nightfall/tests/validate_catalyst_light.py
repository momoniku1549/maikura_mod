from pathlib import Path
import zipfile,tomllib,json
root=Path(__file__).resolve().parents[1]
new=root/'build/libs/nightfall-0.27.0.jar'
old=root.parent.parent/'regalia_release_v26/nightfall-complete-0.26.0.jar'
with zipfile.ZipFile(new) as b,zipfile.ZipFile(old) as a:
    assert not b.testzip()
    meta=tomllib.loads(b.read('META-INF/mods.toml').decode())
    assert {m['modId'] for m in meta['mods']}=={'nightfall','nightfall_weapons_test'}
    assert all(m['version']=='0.27.0' for m in meta['mods'])
    names=set(b.namelist())
    allowed={'assets/nightfall_weapons_test/lang/ja_jp.json','assets/nightfall_weapons_test/lang/en_us.json'}
    for n in a.namelist():
        if n.endswith('/') or n in allowed or n.startswith('META-INF/') or n=='pack.mcmeta':continue
        if n.startswith(('assets/','data/')):
            assert n in names and a.read(n)==b.read(n),n
        elif n.endswith('.class') and not n.startswith(('com/nightfall/weapons/light/CatalystVision','com/nightfall/weapons/gametest/CatalystVisionGameTests')):
            assert n in names,n
    for lang in ('ja_jp','en_us'):
        n=f'assets/nightfall_weapons_test/lang/{lang}.json'
        prior=json.loads(a.read(n));current=json.loads(b.read(n))
        assert prior.pop('tooltip.nightfall.catalyst_vision') != current.pop('tooltip.nightfall.catalyst_vision')
        assert prior==current
    assert a.read('nightfall.mixins.json')==b.read('nightfall.mixins.json')
    for f in ['com/nightfall/weapons/light/CatalystLightBlock.class','com/nightfall/weapons/light/CatalystVision.class','com/nightfall/weapons/client/CatalystCarryPose.class']:
        assert f in names,f
    assert not any(n.startswith('com/nightfall/weapons/light/CatalystLights.class') or n.startswith('com/nightfall/weapons/client/CatalystThirdPerson.class') for n in names)
    for n in names:
        if n.endswith('.json'):json.loads(b.read(n))
    print('PASS: v0.27 IDs/version; all existing models/textures/recipes unchanged; only intended tooltip localization changed; no dynamic-light system.')
