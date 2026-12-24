"""Generate original low-poly shadow infantry cuboids and matching pixel-art UV atlases."""
from pathlib import Path
from PIL import Image, ImageDraw
import math
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'src/main/resources/assets/nightfall/textures/entity'
JAVA=ROOT/'src/main/java/com/nightfall/regalia/client/CommanderSpiritModel.java'
SIZE=128
roles=['sword','archer','guard']
# dark obsidian, cold gunmetal, amethyst; eyes and narrow inlays are fullbright.
COL={
 'cloth':(17,14,28),'base':(21,19,35),'plate':(31,29,49),'rim':(43,38,65),
 'black':(10,8,17),'hood':(22,16,34),'grip':(24,20,35),'edge':(52,43,76),
 'visor':(15,10,26),'rune':(35,28,54),'blade':(24,20,41),'gem':(100,49,164),
 'string':(141,81,206),'shield':(26,23,41)
}
def clamp(c):return tuple(max(0,min(255,int(k))) for k in c)
def color(base,k):return clamp([x+k for x in base])
def f(n):return str(float(n))+'f'
def vec(t):return ','.join(f(v) for v in t)
class Design:
 def __init__(self,role):
  self.role=role
  self.skin=Image.new('RGBA',(SIZE,SIZE),(0,0,0,0))
  self.glow=Image.new('RGBA',(SIZE,SIZE),(0,0,0,0))
  self.draw=ImageDraw.Draw(self.skin); self.light=ImageDraw.Draw(self.glow)
  self.u=0;self.v=33;self.row=0;self.nodes=[]
  for u,v,w,h,d,kind in [(0,0,8,8,8,'black'),(16,16,8,12,4,'cloth'),(40,16,4,12,4,'cloth'),(0,16,4,12,4,'base')]:
   self.paint(u,v,w,h,d,kind)
 def pixel(self,x,y,col=(195,116,255),glow=True):
  self.draw.point((x,y),fill=(*col,255))
  if glow:self.light.point((x,y),fill=(*col,255))
 def paint(self,u,v,w,h,d,kind):
  base=COL[kind]
  faces=[('west',u,v+d,d,h,-4),('front',u+d,v+d,w,h,0),('east',u+d+w,v+d,d,h,4),('back',u+2*d+w,v+d,w,h,-6),('top',u+d,v,w,d,10),('bottom',u+d+w,v,w,d,-8)]
  for name,x,y,a,b,k in faces:
   for yy in range(b):
    for xx in range(a):
     # Broad flat panels, restrained pixel-edged highlights. No random noise.
     shade=k+int(5*(1-yy/max(1,b-1)))+((xx*3+yy*5)%7==0)
     if a>=3 and b>=3 and xx in [0,a-1]:shade+=(-5 if xx==a-1 else 6)
     if a>=3 and yy==b-1:shade-=5
     self.draw.point((x+xx,y+yy),fill=(*color(base,shade),255))
   if kind=='visor' and name=='front' and a>=6:
    ey=y+max(0,b//2)
    for dx in [1,2,a-3,a-2]:
     self.pixel(x+dx,ey,(203,139,255))
   if kind in ['rune','shield'] and name=='front' and a>=3 and b>=3:
    cx=x+a//2;cy=y+b//2
    for dx,dy in [(0,-1),(-1,0),(0,0),(1,0),(0,1)]:
     if x<=cx+dx<x+a and y<=cy+dy<y+b:self.pixel(cx+dx,cy+dy,(137,67,210) if dx or dy else (227,175,255))
    if kind=='shield':
     for j in range(y+1,y+b-1): 
      if j%3==1:self.pixel(x+1,j,(91,43,148));self.pixel(x+a-2,j,(91,43,148))
   if kind=='blade' and name in ['front','back','west','east'] and b>=4:
    for yy in range(y+1,y+b-1):self.pixel(x+(a//2),yy,(133,62,202))
   if kind in ['gem','string']:
    for yy in range(y,y+b):
     for xx in range(x,x+a):
      if kind=='string' or xx==x+a//2:self.pixel(xx,yy,(158,83,225) if kind=='string' else (193,112,255))
 def node(self,parent,name,pos=(0,0,0),rot=(0,0,0)):
  entry={'parent':parent,'name':name,'pos':pos,'rot':rot,'boxes':[]}
  self.nodes.append(entry);return entry
 def box(self,node,p,size,kind='plate'):
  w,h,d=size; width=2*(w+d); height=h+d
  if self.u+width>SIZE:self.u=0;self.v+=self.row+1;self.row=0
  assert self.v+height<=SIZE,(self.role,self.v,height)
  uv=(self.u,self.v);self.paint(*uv,w,h,d,kind)
  node['boxes'].append((uv,p,size,kind));self.u+=width+1;self.row=max(self.row,height)
 def group(self,parent,name,boxes,pos=(0,0,0),rot=(0,0,0)):
  n=self.node(parent,name,pos,rot)
  for p,s,k in boxes:self.box(n,p,s,k)
  return n
 def arms(self,bulky=False,hood=False):
  for side,c in [('right_arm',-1),('left_arm',1)]:
   w=6 if bulky else 5;d=6 if bulky else 5
   self.group(side,'pauldron',[
    ((c-w/2,-2.25,-d/2-.19),(w,3,d),'plate' if not hood else 'hood'),
    ((c-w/2+.5,-2.65,-d/2+.5),(w-1,1,d-1),'rim'),
    ((c-2.25,5.0,-2.25),(5,3,5),'plate'),
    ((c-2.45,8,-2.39),(5,1,5),'rim')])
  for side,offset in [('right_leg',-.27),('left_leg',.27)]:
   self.group(side,'greave',[
    ((-2+offset,3.5,-2.3),(4,4,5),'plate'),
    ((-2+offset-.06,7.6,-2.65),(4,3,5),'plate'),
    ((-2+offset-.1,10.7,-3.0),(4,1,5),'rim')])
 def body(self):
  self.group('body','uniform_trim',[
   ((-4.5,-.1,-2.5),(9,5,5),'plate'),
   ((-3.5,4.5,-2.38),(7,4,5),'base'),
   ((-4.5,8.5,-2.65),(9,2,5),'rim'),
   ((-2,2,-3.05),(4,4,1),'rune'),
   ((-1,8.5,-3.12),(2,1,1),'gem')])
 def helmet(self):
  self.group('head','helm',[
   ((-4.5,-8.3,-4.5),(9,2,9),'plate'),
   ((-4.5,-6.3,-4),(1,6,7),'plate'),
   ((3.5,-6.3,-4),(1,6,7),'plate'),
   ((-4,-6,-4.7),(8,2,1),'visor'),
   ((-3.5,-3.8,-4.5),(7,3,1),'rim'),
   ((-2,-2.5,-5),(4,2,1),'black')])
 def sword(self):
  # weapon rotates from the palm, not the abdomen or shoulder.
  self.group('right_arm','weapon',[
   ((-.5,-2,-.5),(1,5,1),'grip'),
   ((-1.0,2,-1),(2,1,2),'gem'),
   ((-2.5,-3,-1),(5,1,2),'rim'),
   ((-1,-15,-.5),(2,12,1),'blade'),
   ((-.5,-17,-.5),(1,2,1),'edge')],(-1,8.3,-1.7),(1.12,0,0))
 def bow(self):
  weapon=self.group('right_arm','weapon',[
   ((-.5,-2,-.5),(1,4,1),'grip'),
   ((-.7,-8,-1.25),(1,6,2),'plate'),
   ((-.7,2,-1.25),(1,6,2),'plate'),
   ((-.5,-11,-.3),(1,3,2),'rim'),
   ((-.5,8,-.3),(1,3,2),'rim'),
   ((-.5,-12,1.5),(1,1,2),'gem'),
   ((-.5,11,1.5),(1,1,2),'gem'),
   ((-.5,-11,2.5),(1,22,1),'string')],(-1,8.3,-1.7),(1.45,0,0))
 def make(self):
  self.body()
  if self.role=='archer':
   self.group('head','helm',[
    ((-4,-9,-4.25),(8,2,9),'hood'),((-4.6,-7.75,-4.6),(9,1,10),'hood'),
    ((-4.65,-6.5,-4.8),(2,6,9),'hood'),((2.65,-6.5,-4.8),(2,6,9),'hood'),
    ((-3.5,-6,-4.6),(7,2,1),'visor'),
    ((-3.5,-3.9,-4.6),(7,3,1),'black'),
    ((-3.5,-7,3.7),(7,7,1),'hood')])
   self.group('body','mantlet',[
    ((-4.5,-.15,2.05),(9,9,1),'hood'),
    ((-5,-.4,-2.75),(2,3,6),'rim'),((3,-.4,-2.75),(2,3,6),'rim')])
   self.arms(hood=True);self.bow()
  elif self.role=='guard':
   self.helmet()
   self.group('head','crest',[
    ((-1,-10,-3.5),(2,2,7),'rim'),((-1,-4,-5.1),(2,2,1),'rune')])
   self.group('body','cuirass',[
    ((-5,-.4,-2.9),(10,3,6),'rim'),((-4.5,3,-2.9),(9,4,6),'plate')])
   self.arms(bulky=True);self.sword()
   self.group('left_arm','shield',[
    ((-3.5,-2,-.5),(7,11,1),'shield'),
    ((-3,-3,-.5),(6,1,1),'rim'),((-3,9,-.5),(6,1,1),'rim'),
    ((-4,-2,-.6),(1,11,1),'rim'),((3,-2,-.6),(1,11,1),'rim'),
    ((-2.5,0,-1.05),(5,7,1),'rune')],(1,3,-3.0),(0,-.12,.07))
  else:
   self.helmet()
   self.group('head','ridge',[
    ((-1,-9,-4),(2,1,7),'rim')])
   self.arms();self.sword()
  self.skin.save(OUT/f'commander_spirit_{self.role}.png')
  self.glow.save(OUT/f'commander_spirit_{self.role}_eyes.png')
 def java(self):
  lines=[]
  for n in self.nodes:
   out="root.getChild("+repr(n['parent']).replace("'",'"')+").addOrReplaceChild(\""+n['name']+"\",CubeListBuilder.create()"
   for (u,v),p,size,kind in n['boxes']:
    deform=',new CubeDeformation(-.34f,0f,-.34f)' if kind=='string' else ''
    out+=f'\n            .texOffs({u},{v}).addBox({vec(p)},{vec(size)}{deform})'
   out+=f',\n            PartPose.offsetAndRotation({vec(n["pos"])},{vec(n["rot"])}));'
   lines.append('        '+out)
  return '\n'.join(lines)

OUT.mkdir(parents=True,exist_ok=True)
parts=[]
for role in roles:
 d=Design(role);d.make()
 parts.append(f'    private static void {role}(PartDefinition root){{\n{d.java()}\n    }}')
JAVA.write_text('''package com.nightfall.regalia.client;

import com.nightfall.regalia.commander.CommanderSpirit;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;

/** Original role-specific low-poly shadow soldiers. Atlas geometry generated by create_spirits.py. */
public final class CommanderSpiritModel extends HumanoidModel<CommanderSpirit> {
    public static final ModelLayerLocation[] LAYERS={
        new ModelLayerLocation(new ResourceLocation("nightfall","spirit_sword"),"main"),
        new ModelLayerLocation(new ResourceLocation("nightfall","spirit_archer"),"main"),
        new ModelLayerLocation(new ResourceLocation("nightfall","spirit_guard"),"main")};
    public CommanderSpiritModel(ModelPart root){super(root);hat.visible=false;}
    public static LayerDefinition layer(int role){
        MeshDefinition mesh=HumanoidModel.createMesh(CubeDeformation.NONE,0);
        PartDefinition root=mesh.getRoot();
        switch(role){case 1->archer(root);case 2->guard(root);default->sword(root);}
        return LayerDefinition.create(mesh,128,128);
    }
    @Override public void prepareMobModel(CommanderSpirit e,float limbSwing,float limbSwingAmount,float partialTick){
        super.prepareMobModel(e,limbSwing,limbSwingAmount,partialTick);
        rightArmPose=ArmPose.EMPTY;leftArmPose=ArmPose.EMPTY;
        if(e.role()==CommanderSpirit.ARCHER&&e.aiming())rightArmPose=ArmPose.BOW_AND_ARROW;
    }
'''+ '\n'.join(parts)+'\n}\n')
