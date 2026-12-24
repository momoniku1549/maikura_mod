"""Original pixel art and recipe data for Nightfall. No external assets."""
from pathlib import Path
import json, math, random
from PIL import Image,ImageDraw
P=Path(__file__).resolve().parents[1]; assets=P/'src/main/resources/assets/nightfall_weapons_test'; data=P/'src/main/resources/data/nightfall_weapons_test'
def write(p,obj):
 p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n')
def id(n):return 'nightfall_weapons_test:'+n
def recipe(name,pattern,keys,count=1,out=None):
 write(data/'recipes'/f'{name}.json',{'type':'minecraft:crafting_shaped','pattern':pattern,'key':{k:{'item':v} for k,v in keys.items()},'result':{'item':id(out or name),'count':count}})
def shapeless(name,items,count=1):
 write(data/'recipes'/f'{name}.json',{'type':'minecraft:crafting_shapeless','ingredients':[{'item':s} for s in items],'result':{'item':id(name),'count':count}})
recipe('night_shard',['AEA','APA'],{'A':'minecraft:amethyst_shard','E':'minecraft:echo_shard','P':'minecraft:ender_pearl'},2)
recipe('night_steel',[' G ','ONO',' G '],{'G':'minecraft:gold_ingot','O':'minecraft:crying_obsidian','N':'minecraft:netherite_ingot'},2)
recipe('night_core',[' S ','SNS',' S '],{'S':id('night_shard'),'N':'minecraft:nether_star'})
recipe('catalyst',['ISI','SCS','ISI'],{'I':id('night_steel'),'S':id('night_shard'),'C':id('night_core')})
recipe('rapier',[' SI',' IS','GT '],{'I':id('night_steel'),'S':id('night_shard'),'G':'minecraft:gold_ingot','T':'minecraft:stick'})
recipe('eternal_core',['DSD','IEI','DSD'],{'D':'minecraft:dragon_breath','S':id('night_shard'),'I':id('night_steel'),'E':'minecraft:end_crystal'})
shapeless('catalyst_upgrade_1',[id('night_shard')]*4)
shapeless('catalyst_upgrade_2',[id('night_steel')]*2)
shapeless('catalyst_upgrade_3',['minecraft:ender_eye']*8)
shapeless('catalyst_upgrade_4',['minecraft:shulker_shell']*4)
shapeless('combo_crystal',[id('night_shard')]*4+['minecraft:diamond'])
shapeless('void_crystal',[id('night_steel')]*2+['minecraft:echo_shard','minecraft:ender_pearl','minecraft:dragon_breath'])
# Recipe-book discovery on acquisition of any used ingredient (vanilla criterion).
for r in (data/'recipes').glob('*.json'):
 j=json.loads(r.read_text());items=[v['item'] for v in (j.get('key',{}).values() or j.get('ingredients',[]))]
 if not items:continue
 write(data/'advancements'/'recipes'/'nightfall'/r.name,{'parent':'minecraft:recipes/root','criteria':{'has_material':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[items[0]]}]}},'has_recipe':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':id(r.stem)}}},'requirements':[['has_material','has_recipe']],'rewards':{'recipes':[id(r.stem)]}})
write(data/'damage_type'/'void_magic.json',{'message_id':'nightfall_void','scaling':'never','exhaustion':0.1})
# 16 px item sprites: dark outlines, stepped facets.
tex=assets/'textures/item'; models=assets/'models/item';tex.mkdir(parents=True,exist_ok=True)
def crystal(name,palette,mark=None):
 im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im)
 d.polygon([(8,1),(12,4),(14,8),(9,14),(5,13),(2,8),(4,4)],fill=palette[0])
 d.polygon([(8,2),(11,5),(12,8),(8,12),(4,8),(5,5)],fill=palette[1])
 d.polygon([(8,2),(8,7),(4,8),(5,5)],fill=palette[2])
 d.polygon([(8,7),(12,8),(8,12)],fill=palette[3])
 d.line([(8,2),(8,7),(8,12)],fill=palette[2])
 if mark is not None:
  d.rectangle((5,6,10,10),fill=(33,22,48));d.line((6,8,9,8),fill=(230,196,255))
  if mark%2:d.line((8,7,8,9),fill=(230,196,255))
  if mark>=3:d.point((6,6),fill=(233,181,104));d.point((10,10),fill=(233,181,104))
 im.save(tex/f'{name}.png');write(models/f'{name}.json',{'parent':'minecraft:item/generated','textures':{'layer0':id('item/'+name)}})
crystal('night_shard',[(32,15,62),(104,52,180),(192,128,242),(62,27,119)])
crystal('night_core',[(40,16,67),(138,68,227),(228,160,255),(79,31,151)])
crystal('eternal_core',[(35,18,68),(146,89,235),(245,214,255),(88,42,163)],5)
crystal('combo_crystal',[(32,19,55),(114,64,176),(217,160,243),(66,28,119)],1)
crystal('void_crystal',[(26,11,49),(88,38,162),(189,125,253),(51,21,116)],4)
for n in range(1,5):
 crystal(f'catalyst_upgrade_{n}',[(34,16,56),(90+n*12,42+n*9,173+n*12),(174+n*14,114+n*17,238),(66,29,123)],n)
im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im)
d.polygon([(1,9),(5,4),(13,4),(15,8),(11,12),(2,12)],fill=(22,20,28));d.polygon([(2,9),(6,5),(12,5),(14,8),(10,10)],fill=(82,77,100));d.polygon([(2,10),(10,10),(14,8),(11,11),(3,11)],fill=(45,41,58));d.line((5,6,11,6),fill=(142,131,159));d.point((12,8),fill=(176,143,89));im.save(tex/'night_steel.png')
write(models/'night_steel.json',{'parent':'minecraft:item/generated','textures':{'layer0':id('item/night_steel')}})
# Broken atlas: only crystal-exclusive zones are darkened, with fragmented seams.
im=Image.open(tex/'catalyst_atlas.png').convert('RGB');d=ImageDraw.Draw(im)
for tile in [4,13,14,15,5,6,7,11]:
 x,y=(tile%4)*64,(tile//4)*64
 for j in range(y,y+64):
  for i in range(x,x+64):
   r,g,b=im.getpixel((i,j));v=round(.28*r+.45*g+.27*b);im.putpixel((i,j),(v//3+12,v//3+7,v//3+20))
 d.line([(x+16,y+4),(x+21,y+20),(x+13,y+29),(x+37,y+38),(x+29,y+49),(x+42,y+60)],fill=(19,12,28),width=2)
 d.line([(x+37,y+38),(x+50,y+28),(x+55,y+15)],fill=(23,13,32),width=1)
im.save(tex/'catalyst_broken.png')
# Legacy particle fallback; actual sixfold blade mesh, atlas, and model JSON
# are generated by tools/make_sixfold_blade.py (do not overwrite them here).
blade=Image.new('RGB',(32,32),(43,34,70));d=ImageDraw.Draw(blade)
d.rectangle((4,4,27,27),fill=(98,57,182));d.rectangle((10,10,21,21),fill=(152,102,246))
blade.save(tex/'summoned_blade.png')
# Potion icons with a single graphic rather than a stack of vanilla potion icons.
eff=assets/'textures/mob_effect';eff.mkdir(parents=True,exist_ok=True)
for name in ['transcendence','imbued','temporal']:
 im=Image.new('RGBA',(18,18));d=ImageDraw.Draw(im)
 if name=='transcendence':
  for k in range(6):
   a=math.pi*k/3;x=9+round(6*math.cos(a));y=9+round(6*math.sin(a))
   d.polygon([(x,y-2),(x+1,y),(x,y+2),(x-1,y)],fill=(180,113,252,255))
  d.polygon([(9,4),(13,8),(10,14),(5,10),(6,6)],fill=(221,177,255),outline=(94,53,154))
 elif name=='imbued':
  d.line((3,14,14,3),fill=(202,160,255),width=3);d.line((3,9,8,14),fill=(183,145,83),width=2);d.line((2,16,5,13),fill=(103,79,128),width=2)
 else:
  d.ellipse((2,2,15,15),outline=(154,99,221),width=2);d.line((9,4,9,9,12,11),fill=(224,186,255),width=2)
 im.save(eff/f'{name}.png')
# Spell/upgrade text.
ja={
'itemGroup.nightfall_weapons_test.weapons':'Nightfall 装備','item.nightfall_weapons_test.rapier':'夜晶のレイピア','item.nightfall_weapons_test.catalyst':'夜晶の魔導機','item.nightfall_weapons_test.dagger':'夜想のパリングダガー（旧試作）',
'item.nightfall_weapons_test.night_shard':'夜晶の欠片','item.nightfall_weapons_test.night_steel':'夜鋼インゴット','item.nightfall_weapons_test.night_core':'夜晶核','item.nightfall_weapons_test.eternal_core':'永劫晶核','item.nightfall_weapons_test.combo_crystal':'連撃の刻晶','item.nightfall_weapons_test.void_crystal':'虚空の刻晶','item.nightfall_weapons_test.summoned_blade':'六晶魔剣',
'tooltip.nightfall_weapons_test.dagger':'レイピアと反対の手に装備して右クリック：短剣攻撃（旧仕様）','tooltip.nightfall_weapons_test.catalyst':'オフハンド：右クリック 魔力付与／スニーク＋右クリック 時間干渉／R 限界解放（キー変更可）',
'tooltip.nightfall.charge':'魔力 %s/6　強化 +%s','tooltip.nightfall.broken':'破損中：復旧まで %s 秒','tooltip.nightfall.level':'熟練度 Lv.%s　経験値 %s / %s','tooltip.nightfall.skills':'連環刺突 +%s　虚空穿撃 +%s','tooltip.nightfall.rapier':'命中で連撃蓄積。5スタックで虚空穿撃（V：変更可）',
'tooltip.nightfall.upgrade':'強化対象を反対の手に持ち、右クリック','tooltip.nightfall.stage':'強化 +%s → +%s',
'tooltip.nightfall.rapier_broken':'破損中：金床または修繕で修理してください',
'msg.nightfall.upgrade_fail':'強化条件を満たしていません','msg.nightfall.upgrade':'強化 +%s 完了','msg.nightfall.full':'魔力充填完了','msg.nightfall.gift':'夜晶のレイピアを入手した','msg.nightfall.broken':'魔導機が一時破損した','msg.nightfall.unavailable':'魔導機を使用できない状態です','msg.nightfall.cooldown':'能力はクールタイム中','msg.nightfall.no_charge':'魔力が不足しています','msg.nightfall.temporal':'時間干渉','msg.nightfall.imbued':'魔力付与','msg.nightfall.offhand':'魔導機をオフハンドに装備してください','msg.nightfall.no_ultimate':'限界解放には魔力6と正常な魔導機が必要','msg.nightfall.ultimate':'六晶・限界解放','msg.nightfall.finisher':'六晶葬送','msg.nightfall.need_combo':'虚空穿撃には連撃5スタックが必要','msg.nightfall.void':'虚空穿撃','msg.nightfall.repaired':'魔導機の自己修復が完了した',
'hud.nightfall.mana':'魔力 %s/6','hud.nightfall.ultimate':'限界解放 %s秒','hud.nightfall.broken':'破損 %s秒','hud.nightfall.combo':'連撃 %s/5 Lv.%s','key.nightfall.ultimate':'六晶・限界解放／葬送','key.nightfall.void':'虚空穿撃','key.categories.nightfall':'Nightfall',
'effect.nightfall_weapons_test.transcendence':'魔力超越','effect.nightfall_weapons_test.imbued':'魔力付与','effect.nightfall_weapons_test.temporal':'時間干渉','death.attack.nightfall_void':'%1$s は虚空の刃に貫かれた','death.attack.nightfall_void.player':'%1$s は %2$s の虚空の刃に貫かれた'
}
en={
'itemGroup.nightfall_weapons_test.weapons':'Nightfall Equipment','item.nightfall_weapons_test.rapier':'Nightcrystal Rapier','item.nightfall_weapons_test.catalyst':'Nightcrystal Catalyst','item.nightfall_weapons_test.dagger':'Parrying Dagger (legacy)',
'item.nightfall_weapons_test.night_shard':'Nightcrystal Shard','item.nightfall_weapons_test.night_steel':'Nightsteel Ingot','item.nightfall_weapons_test.night_core':'Nightcrystal Core','item.nightfall_weapons_test.eternal_core':'Eternal Core','item.nightfall_weapons_test.combo_crystal':'Flurry Inscription','item.nightfall_weapons_test.void_crystal':'Void Inscription','item.nightfall_weapons_test.summoned_blade':'Sixfold Blade',
'tooltip.nightfall_weapons_test.dagger':'Offhand right click beside rapier: legacy dagger strike','tooltip.nightfall_weapons_test.catalyst':'Offhand: right click Imbue / sneak-right click Temporal / R Overdrive (rebindable)',
'tooltip.nightfall.charge':'Mana %s/6 | Upgrade +%s','tooltip.nightfall.broken':'Broken: %s s until recovery','tooltip.nightfall.level':'Mastery Lv.%s | XP %s / %s','tooltip.nightfall.skills':'Flurry +%s | Void Thrust +%s','tooltip.nightfall.rapier':'Hit to build combo. Use Void Thrust at 5 stacks (V by default).',
'tooltip.nightfall.upgrade':'Hold the equipment in the other hand and right click','tooltip.nightfall.stage':'Upgrade +%s to +%s','tooltip.nightfall.rapier_broken':'Broken: repair on an anvil or with Mending',
'msg.nightfall.upgrade_fail':'Upgrade requirements not met','msg.nightfall.upgrade':'Upgrade +%s complete','msg.nightfall.full':'Mana fully charged','msg.nightfall.gift':'Received the Nightcrystal Rapier','msg.nightfall.broken':'Catalyst temporarily broken','msg.nightfall.unavailable':'Catalyst unavailable','msg.nightfall.cooldown':'Ability on cooldown','msg.nightfall.no_charge':'Not enough mana','msg.nightfall.temporal':'Temporal Interference','msg.nightfall.imbued':'Mana Imbue','msg.nightfall.offhand':'Equip catalyst in offhand','msg.nightfall.no_ultimate':'Overdrive requires 6 mana and functional catalyst','msg.nightfall.ultimate':'Sixfold Overdrive','msg.nightfall.finisher':'Sixfold Funeral','msg.nightfall.need_combo':'Void Thrust requires 5 combo stacks','msg.nightfall.void':'Void Thrust','msg.nightfall.repaired':'Catalyst repaired',
'hud.nightfall.mana':'Mana %s/6','hud.nightfall.ultimate':'Overdrive %ss','hud.nightfall.broken':'Broken %ss','hud.nightfall.combo':'Combo %s/5 Lv.%s','key.nightfall.ultimate':'Sixfold Overdrive / Funeral','key.nightfall.void':'Void Thrust','key.categories.nightfall':'Nightfall',
'effect.nightfall_weapons_test.transcendence':'Mana Transcendence','effect.nightfall_weapons_test.imbued':'Mana Imbue','effect.nightfall_weapons_test.temporal':'Temporal Interference','death.attack.nightfall_void':'%1$s was pierced by the void','death.attack.nightfall_void.player':'%1$s was pierced by %2$s using the void'
}
for i in range(1,5):
 ja[f'item.nightfall_weapons_test.catalyst_upgrade_{i}']=f'魔導機強化晶・第{i}段階'
 en[f'item.nightfall_weapons_test.catalyst_upgrade_{i}']=f'Catalyst Upgrade Crystal {i}'
ja.update({'tooltip.nightfall.upgrade.catalyst_1.name': '解放能力：魔力障壁', 'tooltip.nightfall.upgrade.catalyst_1.effect': '魔力1点につき被ダメージ3%軽減（最大18%）', 'tooltip.nightfall.upgrade.catalyst_2.name': '解放能力：魔力増幅', 'tooltip.nightfall.upgrade.catalyst_2.effect': '魔力1点につき攻撃力5%増加（最大30%）', 'tooltip.nightfall.upgrade.catalyst_3.name': '解放能力：虚空貫通', 'tooltip.nightfall.upgrade.catalyst_3.effect': '通常攻撃の防御貫通20%', 'tooltip.nightfall.upgrade.catalyst_4.name': '解放能力：高速循環', 'tooltip.nightfall.upgrade.catalyst_4.effect': '自然回復間隔：5秒 → 3秒', 'tooltip.nightfall.upgrade.catalyst_5.name': '解放能力：自己再生', 'tooltip.nightfall.upgrade.catalyst_5.effect': '限界解放後の破損時間：120秒 → 90秒', 'tooltip.nightfall.upgrade.combo.name': '連環刺突の強化', 'tooltip.nightfall.upgrade.combo.effect': '1スタックのダメージ増加率 +2ポイント', 'tooltip.nightfall.upgrade.void.name': '虚空穿撃の強化', 'tooltip.nightfall.upgrade.void.effect': '倍率+50ポイント ／ 射程+2 ／ 防御貫通+5ポイント', 'tooltip.nightfall.upgrade.max': '1回につき+1（最大+5）', 'entity.nightfall_weapons_test.summoned_blade': '六晶魔剣'})
write(assets/'lang'/'ja_jp.json',ja);en.update({'tooltip.nightfall.upgrade.catalyst_1.name': 'Unlock: Mana Barrier', 'tooltip.nightfall.upgrade.catalyst_1.effect': '3% damage reduction per mana (max 18%)', 'tooltip.nightfall.upgrade.catalyst_2.name': 'Unlock: Mana Amplification', 'tooltip.nightfall.upgrade.catalyst_2.effect': '5% attack damage per mana (max 30%)', 'tooltip.nightfall.upgrade.catalyst_3.name': 'Unlock: Void Pierce', 'tooltip.nightfall.upgrade.catalyst_3.effect': 'Normal attacks ignore 20% armor', 'tooltip.nightfall.upgrade.catalyst_4.name': 'Unlock: Rapid Circulation', 'tooltip.nightfall.upgrade.catalyst_4.effect': 'Natural recharge: 5s → 3s', 'tooltip.nightfall.upgrade.catalyst_5.name': 'Unlock: Self Restoration', 'tooltip.nightfall.upgrade.catalyst_5.effect': 'Overdrive repair time: 120s → 90s', 'tooltip.nightfall.upgrade.combo.name': 'Upgrade: Flurry', 'tooltip.nightfall.upgrade.combo.effect': '+2 percentage points damage bonus per stack', 'tooltip.nightfall.upgrade.void.name': 'Upgrade: Void Thrust', 'tooltip.nightfall.upgrade.void.effect': '+50 percentage points power / +2 range / +5 points armor pierce', 'tooltip.nightfall.upgrade.max': '+1 per crystal (max +5)', 'entity.nightfall_weapons_test.summoned_blade': 'Sixfold Blade'})
write(assets/'lang'/'en_us.json',en)
# A distinct legacy attack source avoids treating a dagger strike as a normal rapier swing.
write(data/'damage_type'/'dagger_strike.json',{'message_id':'nightfall_dagger','scaling':'never','exhaustion':0.1})
write(data.parent/'minecraft/tags/damage_type/bypasses_cooldown.json',{'replace':False,'values':[id('void_magic')]})
# Combo-ready model: same geometry, variant color only on the long blade.
rapier=json.loads((models/'rapier.json').read_text())
rapier.pop('overrides',None)
ready=json.loads(json.dumps(rapier));ready['textures']['atlas']=id('item/nocturne_voxel_ready');ready['textures']['particle']=id('item/nocturne_voxel_ready')
im=Image.open(tex/'nocturne_voxel.png').convert('RGBA')
w,h=im.size
# The slender flats occupy the isolated rightmost UV region.
for y in range(round(h*.25/16),round(h*13.25/16)):
 for x in range(round(w*14.625/16),round(w*15.875/16)):
  r,g,b,a=im.getpixel((x,y))
  if a and max(r,g,b)>15:
   v=max(r,g,b);im.putpixel((x,y),(min(255,round(r*.65+v*.42+23)),min(255,round(g*.58+v*.14+8)),min(255,round(b*.83+v*.55+49)),a))
im.save(tex/'nocturne_voxel_ready.png');write(models/'rapier_ready.json',ready)
rapier['overrides']=[{'predicate':{id('ready'):1.0},'model':id('item/rapier_ready')}];write(models/'rapier.json',rapier)
ja['death.attack.nightfall_dagger']='%1$s は短剣に貫かれた';ja['death.attack.nightfall_dagger.player']='%1$s は %2$s の短剣に貫かれた'
en['death.attack.nightfall_dagger']='%1$s was struck by a dagger';en['death.attack.nightfall_dagger.player']='%1$s was struck by %2$s with a dagger'
write(assets/'lang/ja_jp.json',ja);write(assets/'lang/en_us.json',en)
