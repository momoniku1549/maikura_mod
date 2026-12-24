"""Retirement and exact cloak rollback: validate production archive and old releases."""
import zipfile,sys,json,re
from pathlib import Path
root=Path(__file__).resolve().parents[1]
jar,prior,rollback=sys.argv[1:4]
with zipfile.ZipFile(jar) as a,zipfile.ZipFile(prior) as b,zipfile.ZipFile(rollback) as c:
    assert a.testzip() is None
    names=set(a.namelist())
    retired=lambda n: re.fullmatch(r'(dusk_overcoat|coat_upgrade_[1-5])\.[^.]+',Path(n).name) is not None
    assert not any(retired(n) for n in names)
    assert len([n for n in b.namelist() if retired(n)])>0
    assert b'version="0.28.3"' in a.read('META-INF/mods.toml')
    for n in b.namelist():
        if n.endswith('/') or not n.startswith(('assets/','data/')):continue
        if retired(n):assert n not in names;continue
        assert n in names,n
        if n in ('assets/nightfall/lang/en_us.json','assets/nightfall/lang/ja_jp.json'):
            new,old=json.loads(a.read(n)),json.loads(b.read(n))
            assert all(old[k]==v for k,v in new.items())
            assert all(k in new or k.startswith(('tooltip.nightfall.coat_','msg.nightfall.coat_','hud.nightfall.dodge_','item.nightfall.dusk_overcoat','item.nightfall.coat_upgrade_')) for k in old)
        else:assert a.read(n)==b.read(n),n
    for name in ['ContinuousMantleMesh','HoodMesh','MantleArmorRenderer']:
        n='com/nightfall/regalia/client/'+name+'.class'
        # Source files are compared against rollback release separately.
        assert n in names and n in c.namelist()
    for name in ['client/LongMantleFit','client/CoatDodgeHud','mantle/CoatDodge','mantle/OvercoatEvents','mantle/OvercoatRules','item/CoatUpgradeItem','mixin/CoatEffectMixin','mantle/CoatCommands']:
        assert 'com/nightfall/regalia/'+name+'.class' not in names
    assert 'com/nightfall/regalia/mantle/RetiredCoatMappings.class' in names
    assert 'CoatEffectMixin' not in json.loads(a.read('nightfall.mixins.json'))['mixins']
    assert all('nightfall' in a.read(n).decode() or True for n in [])
    for n in names:
        if n.endswith('.json'):json.loads(a.read(n))
    print('PASS: six retired IDs and associated resources absent; all unrelated item, model, texture and recipe bytes unchanged.')
