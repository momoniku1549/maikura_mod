"""Build original Nocturne voxel weapons: standard Minecraft element JSON + pixel atlas."""
from pathlib import Path
import json, math
from PIL import Image, ImageDraw

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'src/main/resources/assets/nightfall_weapons_test'
MODELS=ASSETS/'models/item'
TEXTURES=ASSETS/'textures/item'
NS='nightfall_weapons_test'

# Palette: dark tempered iron with cool-toned bevels, aged brass, amethyst.
atlas=Image.new('RGBA',(64,64),(31,31,43,255))
d=ImageDraw.Draw(atlas)
tiles={}
def tile(name,x,y,rows,palette):
    h=len(rows);w=len(rows[0]); assert all(len(r)==w for r in rows)
    for j,r in enumerate(rows):
        for i,p in enumerate(r): atlas.putpixel((x+i,y+j),(*palette[p],255))
    # Minecraft UV units are 0..16 regardless of file size.
    tiles[name]=[x/4,y/4,(x+w)/4,(y+h)/4]

metal={'0':(23,23,34),'1':(37,39,57),'2':(54,58,80),'3':(81,86,113),'4':(115,121,152),'5':(154,161,183),'6':(204,211,225),'v':(104,74,159),'g':(154,127,72)}
gold={'0':(55,40,38),'1':(91,66,47),'2':(136,106,65),'3':(182,146,86),'4':(221,188,117),'5':(242,217,159)}
gem={'0':(39,26,66),'1':(62,38,115),'2':(91,56,168),'3':(128,91,218),'4':(171,133,245),'5':(207,180,255),'6':(241,224,255)}
# Tall blade front: bright pixel bevel, black central ridge, narrow lavender inlay.
blade=[]
for y in range(24):
    blade.append('65321035' if y in (2,3,8,9,14,15,20,21) else '54321035')
tile('blade',0,0,blade,metal)
tile('edge',8,0,['4321','5432','4321','4321']*6,metal)
tile('tip',12,0,['6554','6543','5432','5431','4321','4321','4321','4321'],metal)
tile('steel',16,0,['23333332','34444443','34222223','32111113','32111123','32222223','33333333','12222221'],metal)
tile('dark',24,0,['23333222','32222112','32111112','32101112','32111112','32222112','23333222','12222221'],metal)
tile('guard',32,0,['33333333','4gggggg4','32222223','32111123','32111123','32222223','2gggggg2','11111111'],metal)
tile('gold',40,0,['34444332','45544432','44333321','33222221','33222221','44333321','33322221','11111110'],gold)
tile('grip',48,0,['32333232','22122212','11211121','22122212','32333232','22122212','11211121','22122212'],metal)
tile('ornate_grip',48,8,['23333232','22122212','11g11121','221g2212','3233g232','22122g12','11211121','22122212','23333232','22122212','11211121','2g122212','22g33232','221g2212','11211121','22122212'],metal)
tile('gem',0,32,['00111100','01344310','13455431','14665421','13554321','12443211','01222110','00111100'],gem)
tile('gem_side',8,32,['12333210','23444321','34554321','23443210','12333210','12222110','01111100','00111000'],gem)
tile('rune',16,32,['01111110','12344321','13022031','13244231','13244231','13022031','12344321','01111110'],{**metal,'4':(156,110,221)})
tile('base',24,32,['23333332','34444443','342gg243','32g22g23','32g22g23','342gg243','33333333','12222221'],metal)
# Add a 128px atlas for clear, original hand-painted pixel filigree. Legacy
# regions keep identical normalized UVs, so dagger and blade assets are unchanged.
atlas=atlas.resize((128,128),Image.Resampling.NEAREST)
def detail(name,x,y,w,h,paint):
    patch=Image.new('RGBA',(w,h),(26,28,42,255))
    pen=ImageDraw.Draw(patch)
    paint(pen,w,h)
    atlas.paste(patch,(x,y))
    tiles[name]=[x/8,y/8,(x+w)/8,(y+h)/8]

DARK=(23,26,38); MID=(49,54,75); EDGE=(100,108,135); HILITE=(154,164,183)
BRONZE=(132,99,61); GOLD=(211,170,102); PALE=(241,211,150)
def grip_etch(d,w,h):
    # Navy leather with offset ridged folds and three independent decorative
    # bands. Broader pixel strokes remain legible when held in game.
    for x in range(w):
        col=(25+int(18*(1-abs(x-(w-1)/2)/(w/2))),28+int(17*(1-abs(x-(w-1)/2)/(w/2))),40+int(24*(1-abs(x-(w-1)/2)/(w/2))))
        d.line((x,0,x,h-1),fill=col)
    for y in range(-6,h,9):
        d.line((1,y+5,w-2,y),fill=(60,61,77),width=2)
        d.line((1,y+7,w-2,y+2),fill=(12,15,25),width=2)
    for cy in (8,34):
        d.line([(2,cy+2),(6,cy-1),(10,cy-2),(14,cy-1),(17,cy+2)],fill=BRONZE,width=3)
        d.line([(2,cy+1),(6,cy-2),(10,cy-3),(14,cy-2),(17,cy+1)],fill=GOLD,width=1)
        d.line([(7,cy+1),(9,cy+5),(11,cy+5),(13,cy+1)],fill=GOLD,width=1)
        d.point((10,cy+5),fill=PALE)
    d.rectangle((0,0,1,h-1),fill=(12,14,24));d.rectangle((w-2,0,w-1,h-1),fill=(17,19,30))
def rib_etch(d,w,h,gilt=False):
    d.rectangle((0,0,w-1,h-1),fill=DARK)
    d.rectangle((1,0,2,h-1),fill=EDGE)
    d.rectangle((3,0,w-4,h-1),fill=MID)
    d.rectangle((w-3,0,w-2,h-1),fill=(66,73,96))
    d.line((3,0,3,h-1),fill=HILITE)
    if gilt:
        d.line((w//2,0,w//2,h-1),fill=BRONZE,width=2)
        d.line((w//2-1,0,w//2-1,h-1),fill=GOLD)
    else:
        d.line((w//2,0,w//2,h-1),fill=(31,33,48))
def filigree(d,w,h):
    # Fine paired leaves and silver thorn-scrolls around a small inset stone.
    # Draw with pixel lines rather than packing the center with a solid gold plate.
    d.rectangle((0,0,w-1,h-1),fill=DARK)
    d.rectangle((1,1,w-2,h-2),outline=EDGE,width=1)
    cx=w//2;cy=h//2
    for sign in (-1,1):
        # Mirrored, open teardrops with curled tails.
        pts=[(cx+sign*x,cy+y) for x,y in [(3,0),(5,-3),(8,-5),(10,-3),(10,0),(8,2),(6,1),(5,-1)]]
        d.line(pts,fill=BRONZE,width=2);d.line(pts,fill=GOLD,width=1)
        lower=[(cx+sign*x,cy+y) for x,y in [(3,0),(5,3),(8,5),(10,3),(10,1)]]
        d.line(lower,fill=GOLD,width=1)
        d.point((cx+sign*8,cy-5),fill=PALE)
        d.line([(cx+sign*2,cy-5),(cx+sign*4,cy-8),(cx+sign*6,cy-7)],fill=EDGE)
        d.line([(cx+sign*2,cy+5),(cx+sign*4,cy+8),(cx+sign*6,cy+7)],fill=EDGE)
    d.polygon([(cx,cy-5),(cx+4,cy),(cx,cy+5),(cx-4,cy)],fill=BRONZE)
    d.polygon([(cx,cy-3),(cx+2,cy),(cx,cy+3),(cx-2,cy)],fill=(139,102,224))
    d.point((cx-1,cy-1),fill=(221,199,255))
    for x in (3,w-4):
        d.point((x,3),fill=PALE);d.point((x,h-4),fill=PALE)
def gem_cut(d,w,h):
    # Flat octagonal violet crystal with irregular facets; no borrowed sprites.
    d.rectangle((0,0,w-1,h-1),fill=(32,23,57))
    d.polygon([(4,0),(w-5,0),(w-1,4),(w-1,h-5),(w-5,h-1),(4,h-1),(0,h-5),(0,4)],fill=(92,59,168))
    d.polygon([(4,0),(w-5,0),(w//2,h//2),(0,4)],fill=(193,166,255))
    d.polygon([(w-1,4),(w-1,h-5),(w//2,h//2),(w-5,0)],fill=(132,93,226))
    d.polygon([(0,4),(w//2,h//2),(4,h-1),(0,h-5)],fill=(83,51,156))
    d.polygon([(w//2,h//2),(w-1,h-5),(w-5,h-1),(4,h-1)],fill=(58,38,118))
    d.polygon([(w//2-1,3),(w-6,h//2),(w//2+1,h-5),(4,h//2)],fill=(173,131,246))
    d.line([(4,4),(w//2-1,3),(w-6,h//2)],fill=(235,221,255),width=1)
detail('etched_wrap',64,58,20,42,grip_etch)
detail('black_rib',88,58,12,24,lambda d,w,h:rib_etch(d,w,h,False))
detail('gilt_rib',104,58,12,24,lambda d,w,h:rib_etch(d,w,h,True))
detail('baroque_escutcheon',4,90,28,28,filigree)
detail('cut_amethyst',36,90,22,22,gem_cut)
detail('pommel_frame',64,104,24,20,filigree)
# Keep the exact hilt UVs and add two longitudinal blade textures in free space.
# Engravings are painted, not modeled: face counts and thickness stay identical.
atlas=atlas.resize((256,256),Image.Resampling.NEAREST)
BLADE_REGIONS={
    'rapier':(234,4,20,208,12.65,30.25),
    'dagger':(180,170,28,80,12.15,20.85),
}

def engraved_blade(w,h):
    img=Image.new('RGBA',(w,h),DARK)
    pen=ImageDraw.Draw(img)
    c=w//2
    # Dark iron flats, satin ridges and narrowly polished bevels.
    for x in range(w):
        dist=min(x,w-1-x)
        color=(35,39,54)
        if dist==0: color=(103,113,141)
        elif dist==1: color=(174,183,202)
        elif dist==2: color=(91,101,132)
        elif dist==3: color=(62,70,95)
        elif dist==4: color=(45,51,72)
        elif dist>=c-2: color=(24,27,40)
        pen.line((x,0,x,h-1),fill=color)
    # Inlaid vine: one continuous, unevenly curved stem with small tapering
    # leaves rather than a row of bright, repeated glyphs. The shallow etched
    # shadow and desaturated silver read as part of the steel, not a decal.
    silver=(101,115,139)
    soft=(78,91,114)
    glint=(135,147,168)
    cut=(17,21,33)
    def curve(points):
        # Cubic Bezier sampled to integer pixel centers; never antialias.
        p0,p1,p2,p3=points
        return [tuple(round((1-t)**3*p0[i]+3*(1-t)**2*t*p1[i]+
                        3*(1-t)*t*t*p2[i]+t**3*p3[i]) for i in (0,1))
                for t in [j/48 for j in range(49)]]
    def stem(points,color=silver):
        path=curve(points)
        pen.line([(x+1,y) for x,y in path],fill=cut,width=1)
        pen.line(path,fill=color,width=1)
    def leaf(x,y,dx,dy,wide=1,color=silver):
        # A narrow pointed leaf flowing upwards from a branch junction.
        tip=(x+dx,y-dy)
        side=1 if dx>0 else -1
        mid=(round(x+dx*.62),round(y-dy*.55))
        pts=[(x,y),(mid[0]-side*wide,mid[1]-1),tip,
             (mid[0]+side*wide,mid[1]+1)]
        pen.polygon([(px+1,py) for px,py in pts],fill=cut)
        pen.polygon(pts,fill=color)
        pen.line([(x,y),mid,tip],fill=soft,width=1)
        pen.point(tip,fill=glint)
    if h>100:
        # Long rapier: restrained alternating leaves with unequal spacing,
        # thinning to a nearly invisible tip toward the upper blade.
        root=round(h*.68)
        stem([(c,root),(c-4,root-11),(c-3,root-23),(c,root-34)])
        stem([(c,root-34),(c+4,root-46),(c+3,root-56),(c,root-68)])
        stem([(c,root-68),(c-3,root-80),(c-2,root-88),(c,root-94)],soft)
        stem([(c,root-94),(c+1,root-99),(c+1,root-102),(c,root-106)],(57,67,89))
        leaf(c-2,root-13,-3,14,1)
        leaf(c-1,root-27,5,18,1)
        leaf(c+2,root-49,-5,17,1)
        leaf(c+1,root-64,4,13,1)
        leaf(c-1,root-82,-3,10,1,soft)
    else:
        # Short dagger: one small, matching sprig instead of three lozenges.
        root=round(h*.68)
        stem([(c,root),(c-5,root-9),(c-3,root-17),(c,root-24)])
        stem([(c,root-24),(c+1,root-26),(c+1,root-28),(c,root-30)],soft)
        leaf(c-2,root-8,-5,11,1)
        leaf(c-2,root-16,6,12,1)
    # Original gold split-leaf ornament, tapering toward the spine.
    root=int(h*.95); middle=int(h*.81); top=int(h*.68)
    pen.line((c,top,c,root),fill=BRONZE,width=3)
    pen.line((c,top,c,root),fill=GOLD,width=1)
    for sign in (-1,1):
        wing=max(4,w//2-5)
        for offset in (0,int(h*.065)):
            cy=middle+offset
            path=[(c,cy+int(h*.06)),(c+sign*wing,cy),(c+sign*wing,cy-int(h*.045)),
                  (c+sign*3,cy-int(h*.065)),(c+sign*2,cy-int(h*.03))]
            pen.line(path,fill=BRONZE,width=3)
            pen.line(path,fill=GOLD,width=1)
            pen.point(path[2],fill=PALE)
    cy=root+1;rx=max(3,w//5)
    pen.line([(c,cy-4),(c+rx,cy),(c,cy+4),(c-rx,cy),(c,cy-4)],fill=PALE,width=1)
    pen.point((c,cy),fill=(151,112,229))
    return img

for name,(x,y,w,h,_,_) in BLADE_REGIONS.items():
    atlas.paste(engraved_blade(w,h),(x,y))
atlas.save(TEXTURES/'nocturne_voxel.png')

def engrave(elements,name):
    x,y,w,h,lo,hi=BLADE_REGIONS[name]
    for e in elements:
        if e['name'] not in ('blade shoulder','blade slender flats','blade flats','blade taper','tip step','point'):
            continue
        # A continuous artwork down the entire blade, even at stepped joints.
        uv=[x/16,(y+(hi-e['to'][1])*h/(hi-lo))/16,
            (x+w)/16,(y+(hi-e['from'][1])*h/(hi-lo))/16]
        for side in ('north','south'):
            e['faces'][side]['uv']=[round(t,6) for t in uv]



DIRECTIONS=('north','south','east','west','up','down')
def box(elements,name,lo,hi,mat,*,side=None,end=None,rotation=None,shade=True):
    assert all(-16<=a<b<=32 for a,b in zip(lo,hi)),(name,lo,hi)
    f={}
    for face in DIRECTIONS:
        chosen=mat if face in ('north','south') else side or mat if face in ('east','west') else end or side or mat
        f[face]={'uv':tiles[chosen], 'texture':'#atlas'}
    # Use the two broad blade faces as mirrored counterparts, not different materials.
    e={'name':name,'from':lo,'to':hi,'shade':shade,'faces':f}
    if rotation: e['rotation']={'origin':rotation[0],'axis':rotation[1],'angle':rotation[2],'rescale':False}
    elements.append(e)
# Every box is solid and has a thickness; no transparent plane stack or custom loader.
def guard_bar(elements,name,cx,cy,width,length,angle,material='guard',depth=1.0):
    box(elements,name,[cx-width/2,cy-length/2,8-depth/2],[cx+width/2,cy+length/2,8+depth/2],material,side='dark',end='gold',rotation=([cx,cy,8],'z',angle) if angle else None)

# A connected angular ribbon rather than heavy solid metal. Its bends use the
# standard Minecraft-supported Z angles and a small overlap at joints.
def chain(elements,name,start,segments,width=.52,depth=.48,material='dark'):
    x,y=start
    for i,(angle,length) in enumerate(segments):
        ang=math.radians(angle)
        nx=x+math.sin(ang)*length; ny=y-math.cos(ang)*length
        cx=(x+nx)/2;cy=(y+ny)/2
        mat=material if isinstance(material,str) else material[i]
        if abs(angle)==90:
            box(elements,name+f' {i+1}',[cx-length/2-.12,cy-width/2,8-depth/2],[cx+length/2+.12,cy+width/2,8+depth/2],mat,side='dark',end='steel')
        else:
            box(elements,name+f' {i+1}',[cx-width/2,cy-length/2-.12,8-depth/2],[cx+width/2,cy+length/2+.12,8+depth/2],mat,side='dark',end='steel',rotation=([cx,cy,8],'z',angle) if angle else None)
        x,y=nx,ny
    return x,y

# Original curved metalwork. The standard model format permits 22.5 degree
# increments; a bar can be authored horizontally or vertically to access all
# tangent directions. Varied widths create sharper, less box-like silhouettes.
def ornate_chain(elements,name,start,segments,depth=.46,overlap=.085):
    x,y=start
    for i,segment in enumerate(segments):
        angle,length,width,mat=segment
        ang=math.radians(angle)
        nx=x+math.sin(ang)*length;ny=y-math.cos(ang)*length
        cx=(x+nx)/2;cy=(y+ny)/2
        # Axis-aligned or rotated section, choosing the long axis to satisfy
        # vanilla's allowed element rotations (-45,-22.5,0,22.5,45).
        a=(angle+90)%180-90
        horizontal=abs(a)>45
        if horizontal:
            a=a-90 if a>0 else a+90
            sx,sy=length/2+overlap,width/2
        else:
            sx,sy=width/2,length/2+overlap
        box(elements,f'{name} {i+1}',[cx-sx,cy-sy,8-depth/2],[cx+sx,cy+sy,8+depth/2],
            mat,side='dark',end='steel',rotation=([cx,cy,8],'z',a) if a else None)
        if horizontal:
            # Align the metallic longitudinal bevel to the bar, not its short axis.
            for face in ('north','south'):
                elements[-1]['faces'][face]['rotation']=90
        x,y=nx,ny
    return x,y
def facet_seal(elements,name,cy,cx=8,body_w=1.4):
    # An octagonal, layered silver-dark setting with a faceted violet centerpiece.
    box(elements,name+' setting middle',[cx-body_w/2,cy-.40,7.36],[cx+body_w/2,cy+.40,8.64],'pommel_frame',side='steel')
    for y0,y1,label in [(cy-.65,cy-.40,'bottom'),(cy+.40,cy+.65,'top')]:
        box(elements,name+' setting '+label,[cx-body_w*.32,y0,7.48],[cx+body_w*.32,y1,8.52],'dark',side='steel',end='gold')
    for z0,z1,caplo,caphi,label in [(7.24,7.36,7.13,7.24,'front'),(8.64,8.76,8.76,8.87,'back')]:
        box(elements,name+' crystal bevel '+label,[cx-.45,cy-.45,z0],[cx+.45,cy+.45,z1],
            'gem_side',side='gem_side',shade=False,rotation=([cx,cy,8],'z',45))
        box(elements,name+' amethyst table '+label,[cx-.33,cy-.33,caplo],[cx+.33,cy+.33,caphi],
            'cut_amethyst',side='gem_side',shade=False,rotation=([cx,cy,8],'z',45))
    for x in (cx-.57,cx+.57):
        for z0,z1,label in [(7.16,7.36,'front'),(8.64,8.84,'back')]:
            box(elements,name+' claw '+label,[x-.105,cy-.12,z0],[x+.105,cy+.12,z1],'gold',side='dark',rotation=([x,cy,8],'z',45))
def rapier():
    e=[]
    # Same grip dimensions and pivot as v0.4, now etched with interwoven brass.
    box(e,'wrapped grip',[7.35,5.15,7.43],[8.65,10.85,8.57],'etched_wrap',side='grip')
    # Compact faceted setting, small accents and collars rather than bulky cubes.
    facet_seal(e,'ornamental pommel',4.60,body_w=1.66)
    for y in (5.15,10.45):
        box(e,'beveled collar core',[7.23,y,7.31],[8.77,y+.4,8.69],'pommel_frame',side='dark',end='gold')
        box(e,'fine collar bead',[7.16,y+.11,7.25],[8.84,y+.22,8.75],'gold',side='gold')
    # Ornamented central escutcheon and leaf-shaped shoulders, all shallow.
    box(e,'guard heart',[6.96,10.87,7.55],[9.04,11.57,8.45],'baroque_escutcheon',side='steel')
    box(e,'lower heart bevel',[7.24,10.70,7.64],[8.76,10.87,8.36],'dark',side='steel')
    box(e,'upper heart bevel',[7.20,11.57,7.64],[8.80,11.71,8.36],'dark',side='steel')
    for cx,ang in ((7.16,45),(8.84,-45)):
        box(e,'angled crest leaf',[cx-.26,11.05,7.64],[cx+.26,12.00,8.36],
            'baroque_escutcheon',side='dark',rotation=([cx,11.52,8],'z',ang))
    for z0,z1,label in [(7.40,7.55,'front'),(8.45,8.60,'back')]:
        box(e,'central violet emblem '+label,[7.70,10.96,z0],[8.30,11.56,z1],
            'baroque_escutcheon',side='gold',shade=False,rotation=([8,11.26,8],'z',45))
    # Swept outer basket: arc made from tapering, engraved blackened ribs.
    ornate_chain(e,'outer swept bow',(9.02,11.24),[
        (90,1.45,.72,'black_rib'),(67.5,.95,.62,'black_rib'),(45,.65,.49,'black_rib'),
        (22.5,.68,.40,'black_rib'),(0,1.39,.37,'black_rib'),(-22.5,1.38,.36,'black_rib'),
        (-45,1.53,.37,'black_rib'),(-67.5,1.38,.34,'gilt_rib'),(-45,1.35,.29,'gilt_rib'),
        (-90,.75,.26,'gilt_rib')],depth=.43)
    # Pointed crest: the external horn rises from that continuous curved rib.
    ornate_chain(e,'crown fin',(10.40,11.22),[
        (112.5,.80,.72,'black_rib'),(135,.60,.50,'black_rib'),(112.5,.65,.28,'gilt_rib'),
        (112.5,.43,.10,'black_rib')],depth=.39,overlap=.07)
    # Inner spring/branch, with its own curved fang; not a solid plate.
    ornate_chain(e,'inner crescent',(9.19,11.15),[
        (45,1.05,.55,'black_rib'),(22.5,.75,.39,'black_rib'),(0,.73,.30,'black_rib'),
        (-22.5,.63,.24,'black_rib'),(-45,.65,.18,'gilt_rib'),(-67.5,.36,.10,'black_rib')],depth=.38)
    # Separate tapered counter-quillon and short geometric lower thorn.
    ornate_chain(e,'rising counter quillon',(6.98,11.20),[
        (-90,.95,.57,'black_rib'),(-112.5,.65,.44,'black_rib'),(-135,.74,.29,'gilt_rib'),(-112.5,.45,.10,'black_rib')],depth=.42)
    ornate_chain(e,'counter thorn',(7.08,10.98),[
        (-45,.65,.34,'black_rib'),(-67.5,.62,.23,'black_rib'),(-90,.29,.10,'black_rib')],depth=.34)
    # Open filigree at the lower setting: small branching returns attach to
    # the pommel, with dark roots and bright end only.
    ornate_chain(e,'pommel thorn',(7.45,4.62),[(-112.5,.45,.38,'black_rib'),(-135,.50,.21,'black_rib'),(-112.5,.36,.10,'gilt_rib')],depth=.39)
    ornate_chain(e,'lower spur',(7.44,4.35),[(-67.5,.47,.30,'black_rib'),(-90,.43,.15,'black_rib'),(-112.5,.31,.09,'gilt_rib')],depth=.34)
    # Preserve the long thin blade exactly; only its decorative root is refined.
    box(e,'blade root',[7.08,11.55,7.73],[8.92,12.65,8.27],'baroque_escutcheon',side='edge')
    box(e,'blade shoulder',[7.20,12.65,7.75],[8.80,13.5,8.25],'blade',side='edge')
    box(e,'blade slender flats',[7.31,13.5,7.77],[8.69,26.3,8.23],'blade',side='edge',end='steel')
    box(e,'blade taper',[7.49,26.3,7.82],[8.51,28.45,8.18],'blade',side='edge',end='steel')
    box(e,'tip step',[7.72,28.45,7.86],[8.28,29.65,8.14],'tip',side='edge',end='steel')
    box(e,'point',[7.86,29.65,7.92],[8.14,30.25,8.08],'tip',side='edge',end='steel')
    return e

def dagger():
    e=[]
    box(e,'pommel',[7.16,4.55,7.48],[8.84,5.6,8.52],'base',side='dark')
    for z0,z1,label in [(7.34,7.48,'front'),(8.52,8.66,'back')]:
        box(e,'pommel gem '+label,[7.63,4.71,z0],[8.37,5.45,z1],'gem',side='gem_side',shade=False,rotation=([8,5.08,8],'z',45))
    box(e,'grip',[7.34,5.60,7.42],[8.66,10.40,8.58],'grip')
    for y in [5.60,10.0]:
        box(e,'slim brass collar',[7.24,y,7.32],[8.76,y+.4,8.68],'gold')
    box(e,'guard hub',[6.65,10.4,7.56],[9.35,11.05,8.44],'guard',side='steel')
    guard_bar(e,'left upturned quillon',5.95,11.03,.56,2.25,45,depth=.48)
    guard_bar(e,'left quillon point',5.15,12.07,.42,1.05,22.5,'steel',depth=.35)
    guard_bar(e,'right parry hook',10.05,11.03,.56,2.25,-45,depth=.48)
    guard_bar(e,'right hook point',10.85,12.07,.42,1.05,-22.5,'steel',depth=.35)
    box(e,'guard stone front',[7.53,10.52,7.39],[8.47,10.96,7.56],'rune',side='gold',shade=False)
    box(e,'guard stone back',[7.53,10.52,8.44],[8.47,10.96,8.61],'rune',side='gold',shade=False)
    box(e,'ricasso',[6.95,11.05,7.70],[9.05,12.15,8.30],'base',side='steel')
    box(e,'blade flats',[6.98,12.15,7.74],[9.02,17.9,8.26],'blade',side='edge',end='steel')
    box(e,'blade taper',[7.23,17.9,7.80],[8.77,19.1,8.20],'blade',side='edge',end='steel')
    box(e,'tip step',[7.55,19.1,7.85],[8.45,20.2,8.15],'tip',side='edge',end='steel')
    box(e,'point',[7.83,20.2,7.91],[8.17,20.85,8.09],'tip',side='edge',end='steel')
    return e
def model(e,rapier):
    # GUI positions center complete silhouette in icon; held models use vanilla-like
    # orientation and grip centered at y=8, not the midpoint of the entire sword.
    s=.53 if rapier else .80
    gui_s=.65 if rapier else .98
    mid=17 if rapier else 12.75
    a=math.radians(-40)
    # Account for asymmetry of the guard: center the actual projected bounding box.
    projected=[]
    axial=[]
    for element in e:
        r=element.get('rotation')
        for x in (element['from'][0],element['to'][0]):
            for y in (element['from'][1],element['to'][1]):
                if r:
                    cx,cy,_=r['origin'];b=math.radians(r['angle'])
                    x1=cx+(x-cx)*math.cos(b)-(y-cy)*math.sin(b)
                    y1=cy+(x-cx)*math.sin(b)+(y-cy)*math.cos(b)
                else:x1,y1=x,y
                axial.append(y1)
                x1-=8;y1-=8
                projected.append((x1*math.cos(a)-y1*math.sin(a),x1*math.sin(a)+y1*math.cos(a)))
    offset=[round(-gui_s*(min(v[i] for v in projected)+max(v[i] for v in projected))/2,4) for i in range(2)]+[0]
    def tr(rot,t,s):return {'rotation':rot,'translation':t,'scale':[s]*3 if isinstance(s,(int,float)) else s}
    # Vanilla 16x16 sword silhouette spans the full diagonal. Standard item
    # scales: 0.85 third person, 0.68 first person. Match total physical length.
    # Only longitudinal scale is changed; transverse blade/guard/grip thickness
    # and grip origin stay the same as v0.3.
    ratio=1.55 if rapier else .65
    length=max(axial)-min(axial)
    held_y=round(16*math.sqrt(2)*.85*ratio/length,5)
    first_y=round(16*math.sqrt(2)*.68*ratio/length,5)
    held=[.78 if rapier else .79,held_y,.78 if rapier else .79]
    first=[.70 if rapier else .79,first_y,.70 if rapier else .79]
    print(f"normalized length ratio {ratio:.2f}, source {length:.3f}, third Y {held_y}, first Y {first_y}")
    # World-drop renderer uses a 0.5 vanilla sword scale, not its held scale.
    # Keep the item above the floor during the standard bobbing animation.
    ground_y=round(16*math.sqrt(2)*.5*ratio/length,5)
    ground_width=round(held[0]*.5/.85,5)
    ground_t=round(.48-(min(axial)-4)*ground_y,5)
    display={
      'gui':tr([0,0,-40],offset,gui_s),
      'fixed':tr([0,0,0],[0,-s*(mid-8),0],s),
      'ground':tr([0,0,0],[0,ground_t,0],[ground_width,ground_y,ground_width]),
      # ItemInHandLayer applies RX(-90) RY(180) then translates to (±1,2,-10).
      # Model grip pivot (8,8,8) maps to local arm hand center (±1,8,0).
      # A straight vertical model needs 45° less Z rotation than the vanilla diagonal sprite.
      # Turn the basket away from the forearm (same blade axis, opposite flat).
      'thirdperson_righthand':tr([0,90,-10],[0,-2,2],held),
      'thirdperson_lefthand':tr([0,-90,10],[0,-2,2],held),
      # Match the reference vanilla sword's sprite-grip center; the left
      # translation X is mirrored automatically by the ItemTransform class.
      'firstperson_righthand':tr([0,90,20],[1.13,-.866,-.350],first),
      'firstperson_lefthand':tr([0,-90,-20],[1.13,-.866,-.350],first),
    }
    return {'credit':'Original Nightfall Nocturne voxel weapons','gui_light':'front','ambientocclusion':False,
        'textures':{'atlas':f'{NS}:item/nocturne_voxel','particle':f'{NS}:item/nocturne_voxel'},
        'display':display,'elements':e}

for name,elems in [('rapier',rapier()),('dagger',dagger())]:
    engrave(elems,name)
    path=MODELS/f'{name}.json'
    path.write_text(json.dumps(model(elems,name=='rapier'),ensure_ascii=False,indent=2)+'\n')
    print(name,len(elems),'elements',sum(len(e['faces']) for e in elems),'quads')
