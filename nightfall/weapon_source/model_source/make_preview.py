from PIL import Image,ImageDraw,ImageFont
from pathlib import Path
p=Path(__file__).parent
w,h=1460,895
im=Image.new('RGB',(w,h),(17,19,27));d=ImageDraw.Draw(im)
bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf';font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
def text(x,y,s,size,b=False,fill=(222,226,238),anchor=None):
 d.text((x,y),s,font=ImageFont.truetype(bold if b else font,size),fill=fill,anchor=anchor)
text(40,28,'NIGHTFALL  /  AETHER CATALYST',34,True)
text(41,76,'v0.5  •  Actual 3D model render',18,False,(159,167,186))
for name,x,width,label in [('front',36,450,'FRONT'),('angle',505,450,'THREE-QUARTER'),('back',974,450,'REAR')]:
 d.rounded_rectangle((x,124,x+width,825),radius=13,fill=(35,39,52),outline=(58,63,80),width=1)
 # Match all three physical extents with consistent image scaling.
 pic=Image.open(p/(name+'.png')).convert('RGBA')
 pic.thumbnail((width,655),Image.Resampling.LANCZOS)
 im.paste(pic,(x+(width-pic.width)//2,137+(655-pic.height)//2),pic)
 text(x+width//2,798,label,15,True,(196,202,219),'mm')
text(40,850,'1,932 triangles   /   2 materials   /   256 × 256 color + emissive atlas   /   fixed nucleus • 6 drifting shards',17,False,(175,184,204))
im.save(p/'Nightfall_Floating_Catalyst_Preview_v0.5.png')
