from PIL import Image,ImageDraw
import random, math
from pathlib import Path
root=Path(__file__).parent
random.seed(42)
# Shared atlas (16 cells, 64x64 each); opaque and pixel-compatible.
base=Image.new('RGB',(256,256),(38,39,48))
em=Image.new('RGB',(256,256),(0,0,0))
pal={
0:(49,51,65), 1:(101,106,122), 2:(28,29,40),3:(143,119,82),
4:(76,57,109),5:(73,47,133),6:(118,72,182),7:(184,133,239),
8:(62,65,82),9:(40,43,55),10:(86,76,65),11:(150,105,225),
12:(53,55,71),13:(97,87,115),14:(57,29,99),15:(124,87,171)
}
for t,col in pal.items():
 x=(t%4)*64;y=(t//4)*64
 p=Image.new('RGB',(64,64),col);d=ImageDraw.Draw(p)
 # matte grain in 2 pixel clusters with a long axis.
 for j in range(0,64,2):
  for i in range(0,64,2):
   n=random.choice([-4,-2,0,0,0,1,3,6])
   d.rectangle((i,j,i+1,j+1),fill=tuple(max(0,min(255,c+n)) for c in col))
 if t in (0,1,2,3,8,9,10,12,13):
  light=tuple(min(c+16,255) for c in col); shadow=tuple(max(c-12,0) for c in col)
  d.line((5,0,5,63),fill=light,width=2);d.line((59,0,59,63),fill=shadow,width=2)
 if t==8:
  # Original Art Deco motif appropriate to a ritual mechanism.
  for j in range(5,64,22):
   d.line([(13,j+11),(24,j+1),(36,j+1),(47,j+11)],fill=(115,109,139),width=1)
   d.line([(19,j+13),(32,j+5),(43,j+13)],fill=(141,127,101),width=1)
 if t==12:
  # Discontinuous purple arc-lines, set into black metal.
  for j in (7,28,48):
   d.line([(18,j),(24,j+5),(32,j+5),(39,j+12),(46,j+12)],fill=(155,106,229),width=2)
  e=Image.new('RGB',(64,64));ed=ImageDraw.Draw(e)
  for j in (7,28,48):
   ed.line([(18,j),(24,j+5),(32,j+5),(39,j+12),(46,j+12)],fill=(91,34,192),width=2)
  em.paste(e,(x,y))
 if t in (5,6,7,11,14,15):
  # Faceted purple material with vertical crystallization strokes and
  # subtle edge breakup. The opaque core avoids alpha sorting.
  a=tuple(min(255,c+25) for c in col)
  for i in range(5,63,11):
   j=random.randint(4,34)
   d.line((i,j,i,min(63,j+random.randint(10,45))),fill=a,width=1)
  e=Image.new('RGB',(64,64),tuple(min(255,round(c*.83)) for c in col));ed=ImageDraw.Draw(e)
  for k in range(5,62,9):
   j=random.randint(0,36);ed.line((k,j,k,min(63,j+25)),fill=tuple(min(255,c+20) for c in col),width=1)
  em.paste(e,(x,y))
 base.paste(p,(x,y))
# Core-exclusive facets. Broad pixel gradients suggest light inside the gem
# without stripes, outlines, bands, or a separate geometry/glow pass.
# Differently toned planes accentuate the silhouette and keep a violet hue.
palette={
 4:((43,15,99),(153,73,244)),
 13:((73,22,132),(191,111,252)),
 14:((34,11,89),(128,48,218)),
 15:((116,39,171),(232,165,255)),
}
for tile,(dark,bright) in palette.items():
    x=(tile%4)*64;y=(tile//4)*64
    face=Image.new('RGB',(64,64));light=Image.new('RGB',(64,64))
    d=ImageDraw.Draw(face);e=ImageDraw.Draw(light)
    for j in range(0,64,2):
        for i in range(0,64,2):
            u=(i+.5)/63;v=(j+.5)/63
            # Diffuse internal glow, tapering softly at both crystal tips.
            t=.13+.87*math.exp(-((u-.39)/.58)**2-((v-.48)/.40)**2)
            t=round(t*30)/30
            rgb=tuple(round(a+(b-a)*t) for a,b in zip(dark,bright))
            d.rectangle((i,j,i+1,j+1),fill=rgb)
            e.rectangle((i,j,i+1,j+1),fill=tuple(round(c*.72) for c in rgb))
    base.paste(face,(x,y));em.paste(light,(x,y))
base.save(root/'Nightfall_Catalyst_Atlas.png')
em.save(root/'Nightfall_Catalyst_Emissive.png')
