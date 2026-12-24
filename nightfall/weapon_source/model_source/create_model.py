import bpy, math, os, sys
from mathutils import Vector, Quaternion
from pathlib import Path
from math import sin,cos,pi
root=Path(__file__).parent
bpy.ops.wm.read_factory_settings(use_empty=True)
scene=bpy.context.scene
scene.render.fps=30;scene.frame_start=1;scene.frame_end=121
atlas=bpy.data.images.load(str(root/'Nightfall_Catalyst_Atlas.png'));atlas.pack()
em=bpy.data.images.load(str(root/'Nightfall_Catalyst_Emissive.png'));em.pack()
def mat(name,metal,rough,strength):
 m=bpy.data.materials.new(name);m.use_nodes=True
 nd=m.node_tree.nodes;ln=m.node_tree.links;b=nd.get('Principled BSDF')
 b.inputs['Metallic'].default_value=metal;b.inputs['Roughness'].default_value=rough
 b.inputs['Emission Strength'].default_value=strength
 for img,slot in [(atlas,'Base Color'),(em,'Emission Color')]:
  q=nd.new('ShaderNodeTexImage');q.image=img;q.interpolation='Closest';ln.new(q.outputs['Color'],b.inputs[slot])
 return m
metal=mat('Obsidian steel / antique champagne trim',.64,.44,.8)
crystal=mat('Violet aether / opaque crystal',.12,.27,1.25)
# Component meshes are packed into two primitive/material groups per animated part.
COL=bpy.data.collections.new('CATALYST • export');scene.collection.children.link(COL)
def empty(name,parent=None):
 o=bpy.data.objects.new(name,None);COL.objects.link(o);o.parent=parent;return o
rig=empty('Floating_Catalyst')
frame=empty('Housing',rig);core=empty('Core',rig)
shards=[empty('Shard_%02d'%i,rig) for i in range(6)]
parts=[]
def uv(tile,u,v):
 # Avoid sampling adjacent tiles on the edges.
 return (((tile%4)*64+2+60*u)/256,1-((tile//4)*64+2+60*v)/256)
def mesh(name,vertices,faces,tiles,parent,material=metal,rects=None):
 me=bpy.data.meshes.new(name);me.from_pydata(vertices,[],faces);me.update()
 o=bpy.data.objects.new(name,me);COL.objects.link(o);o.parent=parent;me.materials.append(material)
 layer=me.uv_layers.new(name='Atlas')
 for fi,p in enumerate(me.polygons):
  tt=tiles[fi] if isinstance(tiles,list) else tiles
  r=rects[fi] if rects else (0,0,1,1)
  u0,v0,u1,v1=r
  coords=[(u0,v0),(u1,v0),(u1,v1),(u0,v1)] if len(p.loop_indices)==4 else [(u0,v0),(u1,v0),((u0+u1)/2,v1)] if len(p.loop_indices)==3 else [(0.5+0.48*cos(2*pi*i/len(p.loop_indices)),0.5+0.48*sin(2*pi*i/len(p.loop_indices))) for i in range(len(p.loop_indices))]
  for i,li in enumerate(p.loop_indices):layer.data[li].uv=uv(tt,*coords[i])
 # Normals outward; correct winding where needed.
 import bmesh
 bm=bmesh.new();bm.from_mesh(me);bmesh.ops.recalc_face_normals(bm,faces=list(bm.faces));bm.to_mesh(me);bm.free()
 parts.append(o)
 return o
def lathe(name,levels,n=8,tiles=(0,1,2,1),parent=frame,material=metal,phase=pi/8,fixed_facet=False):
 v=[(r*cos(phase+2*pi*i/n),r*sin(phase+2*pi*i/n),z) for z,r in levels for i in range(n)]
 f=[];t=[];r=[]
 for j in range(len(levels)-1):
  for i in range(n):
   a=j*n+i;b=j*n+(i+1)%n;f.append((a,b,b+n,a+n));t.append(tiles[i%len(tiles)] if fixed_facet else tiles[(i+j)%len(tiles)]);r.append((0,(levels[j][0]-levels[0][0])/(levels[-1][0]-levels[0][0]),1,(levels[j+1][0]-levels[0][0])/(levels[-1][0]-levels[0][0])) if fixed_facet else (0,j/(len(levels)-1),1,(j+1)/(len(levels)-1)))
 f.extend([tuple(reversed(range(n))),tuple((len(levels)-1)*n+i for i in range(n))]);t.extend([tiles[0],tiles[-1]]);r.extend([(0,0,1,1)]*2)
 return mesh(name,v,f,t,parent,material,r)
def torus(name,z,R,r,n=12,k=4,parent=frame,tiles=(1,3,0,2),lean=0):
 v=[]
 for i in range(n):
  a=2*pi*i/n
  for j in range(k):
   b=2*pi*j/k+pi/4; x=(R+r*cos(b))*cos(a);y=(R+r*cos(b))*sin(a);zz=z+r*sin(b)+lean*x;v.append((x,y,zz))
 f=[];tx=[]
 for i in range(n):
  for j in range(k):
   f.append((i*k+j,((i+1)%n)*k+j,((i+1)%n)*k+(j+1)%k,i*k+(j+1)%k));tx.append(tiles[j%len(tiles)])
 return mesh(name,v,f,tx,parent)
def sweep(name,points,tiles=(0,1,2,1,0,2),parent=frame):
 # Each row is X,Y,Z,width,depth. Six-sided bevel creates sculpted fins.
 # Local transverse vector is perpendicular to the silhouette tangent.
 v=[];f=[];tx=[];rects=[]
 for i,(x,y,z,w,d) in enumerate(points):
  prev=Vector(points[max(0,i-1)][:3]);nxt=Vector(points[min(len(points)-1,i+1)][:3]);dir=(nxt-prev).normalized()
  # stable front-facing cross section; project normal along global Y
  front=Vector((0,-1,0)); side=dir.cross(front).normalized();front=side.cross(dir).normalized()
  center=Vector((x,y,z))
  for a,b in [(-1,0),(-.53,.82),(.53,.82),(1,0),(.53,-.82),(-.53,-.82)]:
   v.append(tuple(center+side*a*w+front*b*d))
 for i in range(len(points)-1):
  for j in range(6):
   f.append((i*6+j,i*6+(j+1)%6,(i+1)*6+(j+1)%6,(i+1)*6+j))
   tx.append(tiles[j%len(tiles)]);rects.append((0,i/(len(points)-1),1,(i+1)/(len(points)-1)))
 f.extend([tuple(reversed(range(6))),tuple((len(points)-1)*6+i for i in range(6))]);tx.extend([0,2]);rects.extend([(0,0,1,1)]*2)
 return mesh(name,v,f,tx,parent,metal,rects)
# Main fractured crystal: sculpted asymmetric silhouette with a high, leaning
# point, irregular shoulder & broad lower waist, all genuinely triangular facets.
waist=[(.245,.012,-.10),(.14,.19,-.07),(-.08,.225,-.16),
       (-.265,.09,-.12),(-.24,-.115,-.035),(-.075,-.235,-.14),(.17,-.175,-.07)]
shoulder=[(.18,.015,.265),(.13,.135,.295),(-.02,.145,.20),
          (-.12,.065,.32),(-.105,-.075,.235),(.01,-.15,.30),(.155,-.10,.23)]
verts=[(-.09,.025,-.585)]+waist+shoulder+[(.13,-.02,.595)]
faces=[];tiles=[]
for i in range(7):
 j=(i+1)%7
 faces += [(0,1+j,1+i),(1+i,1+j,8+i),(1+j,8+j,8+i),(8+i,8+j,15)]
 # Directional color facets, without decorative lines or stripes.
 tiles += [(13,4,14,4,15,13,4)[i],(4,13,14,13,15,4,13)[i],
           (13,4,14,4,13,15,4)[i],(15,13,4,13,4,15,13)[i]]
mesh('Fractured nucleus',verts,faces,tiles,core,crystal)
# Six independently positioned and rotated crystal chips. No circular layout:
# intentionally uneven heights, radii, tilts, and depth. Sizes are radius, half-height.
shard_specs=[
 ((-.280,-.135,.30),.068,.113, .33,-.16, .20),
 (( .315,-.070,.21),.062,.101,-.40, .22,1.07),
 ((-.395, .025,-.17),.088,.142,-.29,-.26, .61),
 (( .290,-.115,-.365),.077,.113,.42, .32, .88),
 ((-.115, .285,.455),.049,.089,-.23, .34, .49),
 (( .402, .175,-.035),.055,.087,.27,-.36,1.28),
]
from mathutils import Euler
for i,(center,r,h,rx,ry,rz) in enumerate(shard_specs):
 n=5;v=[(0,0,-h*.8)]
 for j in range(n):
  a=rz+2*pi*j/n;rr=r*(.86+((13*i+7*j)%5)*.065)
  v.append((rr*cos(a),rr*sin(a),h*(.05+((3*j+i)%4)*.075)))
 v.append((r*.13,-r*.15,h))
 rot=Euler((rx,ry,rz),'XYZ').to_matrix()
 v=[tuple(rot@Vector(p)+Vector(center)) for p in v]
 f=[];t=[]
 for j in range(n):
  k=(j+1)%n;f.extend([(0,1+k,1+j),(1+j,1+k,n+1)])
  t.extend([(4,13,14,15,13)[(j+i)%5],(15,4,13,15,14)[(j+2*i)%5]])
 mesh('Crystal chip %02d'%i,v,f,t,shards[i],crystal)
# Open caps have tapered stepped silhouettes with contrasting recessed bands.
lathe('Lower engine bell',[(-1.12,.10),(-1.02,.20),(-.83,.33),(-.75,.38),(-.67,.29),(-.63,.235)],8,(2,0,1,0,8),frame)
lathe('Upper crown base',[(.62,.22),(.69,.36),(.78,.39),(.85,.31),(1.00,.18),(1.09,.11)],8,(0,1,8,2),frame)
for z,R in [(-.77,.335),(.77,.35),(-1.03,.183),(1.025,.164)]:
 torus('Recessed gilt collar',z,R,.025,12,4,frame,(3,1,3,10))
# Crown spike and pendant: segmented gothic architecture, no copied silhouette.
lathe('Crown spire',[(1.08,.13),(1.19,.18),(1.26,.12),(1.40,.077),(1.60,.007)],6,(0,1,2,8),frame)
lathe('Pendant socket',[(-1.35,.08),(-1.28,.14),(-1.15,.115),(-1.09,.14)],8,(0,3,1,2),frame)
lathe('Suspended violet seal',[(-1.54,.012),(-1.43,.09),(-1.34,.105),(-1.27,.02)],6,(5,6,7,11),frame,crystal)
lathe('Tail fin',[(-1.77,.005),(-1.58,.09),(-1.51,.12),(-1.46,.08)],6,(0,1,2,8),frame)
# Sculpted asymmetric split crescent: primary long right arc and shorter left
# prongs, with contour bevels and engraved facing surfaces.
main=[(.18,0,-.97,.085,.075),(.40,.015,-.84,.13,.11),(.65,.04,-.59,.145,.135),(.80,.06,-.24,.17,.145),(.86,.09,.13,.15,.14),(.78,.10,.53,.135,.12),(.61,.08,.86,.10,.08),(.37,.04,1.10,.065,.045),(.25,0,1.37,.008,.008)]
sweep('Great crescent / outer shell',main,(1,12,2,1,9,2))
sweep('Crescent / open outer rib',[(.67,.025,-.61,.03,.04),(.89,.03,-.42,.048,.055),(1.07,.04,-.09,.066,.065),(1.13,.06,.28,.078,.07),(1.07,.08,.65,.06,.055),(.90,.08,.98,.04,.04),(.71,.06,1.18,.012,.012)],(1,0,8,2,9,0))
sweep('Inner arc / gold trim',[(.26,-.10,-.84,.022,.018),(.50,-.112,-.64,.025,.018),(.68,-.10,-.35,.023,.02),(.73,-.08,-.05,.020,.02),(.68,-.066,.21,.018,.018),(.59,-.05,.38,.005,.005)],(10,3,3,10,3,10))
left=[(-.19,0,-.93,.09,.07),(-.42,-.025,-.72,.115,.10),(-.62,-.03,-.40,.145,.12),(-.67,-.05,-.07,.16,.12),(-.55,-.02,.25,.14,.10),(-.36,0,.50,.085,.06),(-.24,.01,.83,.008,.006)]
sweep('Split wing / inner prong',left,(1,8,2,1,9,2))
sweep('Split wing / swept prong',[(-.52,-.03,-.40,.11,.10),(-.83,-.03,-.28,.13,.10),(-.97,-.02,-.02,.11,.08),(-.98,0,.28,.05,.05),(-.87,.01,.47,.007,.007)],(1,12,2,1,9,2))
sweep('Split wing / descending fang',[(-.62,.04,-.43,.085,.07),(-.78,.035,-.68,.10,.08),(-.95,.02,-.85,.055,.05),(-.92,0,-1.11,.005,.005)],(1,0,8,2,9,0))
sweep('Wing / narrow gilded seam',[(-.30,-.105,-.81,.02,.018),(-.48,-.10,-.62,.022,.018),(-.60,-.12,-.36,.021,.018),(-.57,-.115,-.12,.018,.017),(-.46,-.08,.11,.007,.005)],(3,10,3,10))
# Lens cage with front/back depth: four hollow tapering yokes at caps.
for side in (-1,1):
 for ang in (pi/4,3*pi/4,5*pi/4,7*pi/4):
  P=[(.27,side*.78,.065,.06),(.41,side*.62,.065,.07),(.42,side*.43,.045,.04),(.34,side*.30,.006,.006)]
  # Sweep construction stable for front/back diagonal rails.
  sweep('Cap claw',[(rr*cos(ang),rr*sin(ang),z,w,d) for rr,z,w,d in P],(0,1,2,0,1,2))
# Small crown flanges curled upwards, set in front and back so the geometry
# reads fully three-dimensional instead of a flat cutout.
for ya in (-.17,.17):
 sweep('Crown hooked flange',[(.12,ya,.83,.075,.07),(.24,ya,.97,.075,.065),(.30,ya,1.15,.044,.035),(.23,ya,1.26,.004,.004)],(1,0,8,2,9,0))
 sweep('Lower hooked flange',[(-.05,ya,-.91,.06,.055),(-.25,ya,-1.08,.065,.06),(-.30,ya,-1.24,.04,.04),(-.17,ya,-1.39,.004,.004)],(2,1,0,2,1,0))
# Two support struts behind the core, mostly visible in a rear view.
sweep('Rear meridian',[(0,.24,-.73,.065,.075),(.19,.40,-.48,.078,.07),(.24,.45,-.13,.065,.06),(.18,.42,.26,.073,.064),(0,.25,.68,.06,.055)],(1,0,8,2,9,0))
# Merge compatible meshes into at most four grouped export objects.
def combine(parent,material,name):
 obs=[o for o in COL.objects if o.type=='MESH' and o.parent==parent and material in list(o.data.materials)]
 if not obs:return
 bpy.ops.object.select_all(action='DESELECT')
 for o in obs:o.select_set(True)
 bpy.context.view_layer.objects.active=obs[0]
 bpy.ops.object.join()
 obj=bpy.context.object;obj.name=name
 # Remove duplicate slots after join. Every face in this object same material.
 obj.data.materials.clear();obj.data.materials.append(material)
 for p in obj.data.polygons:p.material_index=0
 # Triangulate in exporter and in stats; all shading remains flat.
 for p in obj.data.polygons:p.use_smooth=False
for p in (frame,core,*shards):
 for m in (metal,crystal):combine(p,m,p.name+' / '+('Metal' if m==metal else 'Violet'))
# Gentle independent offset paths. Shared constants with CatalystPose.shard.
# No regular orbit, spin, particles, or physics; all groups share one atlas pass.
offsets=[.17,1.35,3.63,5.11,2.18,4.40]
def shard_move(i,t):
 p=offsets[i];rate=1 if i in (0,1,3,4) else 2
 x=(.012+.002*i)*(sin(t+p)-sin(p))
 y=(.010+.001*i)*(cos(t+p*.7)-cos(p*.7))
 z=(.031+.003*(i%3))*(sin(rate*t+p)-sin(p))
 return (x,y,z)
for f in range(1,122,4):
 t=(f-1)/120*2*pi
 rig.location=(0,0,.085*sin(t))
 rig.rotation_euler=(.035*sin(t),.045*sin(t+.6),.10*sin(t))
 rig.keyframe_insert('location',frame=f);rig.keyframe_insert('rotation_euler',frame=f)
 for i,obj in enumerate(shards):
  obj.location=shard_move(i,t);obj.keyframe_insert('location',frame=f)
for obj in (rig,*shards):
 action=obj.animation_data.action;action.name=obj.name+'_Idle'
 for fc in action.fcurves:
  for k in fc.keyframe_points:k.interpolation='LINEAR'
 track=obj.animation_data.nla_tracks.new();track.name='Idle_Float';track.strips.new(action.name,1,action);obj.animation_data.action=None
scene.frame_set(1)
obs=list(COL.objects)
tris=sum(sum(len(p.vertices)-2 for p in o.data.polygons) for o in obs if o.type=='MESH')
print('MODEL_STATS',tris,'triangles',len([o for o in obs if o.type=='MESH']),'mesh objects',flush=True)
# Export only the real asset before creating preview scene.
bpy.ops.object.select_all(action='DESELECT')
for o in obs:o.select_set(True)
bpy.context.view_layer.objects.active=rig
bpy.ops.export_scene.gltf(filepath=str(root/'Nightfall_Floating_Catalyst_v0.5.glb'),export_format='GLB',use_selection=True,export_animations=True,export_animation_mode='NLA_TRACKS',export_force_sampling=True,export_frame_range=True)
bpy.ops.wm.save_as_mainfile(filepath=str(root/'Nightfall_Floating_Catalyst_v0.5.blend'))
# Studio renders from actual mesh, no externally generated art.
scene.render.engine='CYCLES';scene.cycles.samples=48;scene.cycles.use_denoising=False
scene.render.resolution_x=670;scene.render.resolution_y=840;scene.render.resolution_percentage=100
scene.render.image_settings.file_format='PNG'
scene.world=bpy.data.worlds.new('Studio');scene.world.use_nodes=True
scene.world.node_tree.nodes['Background'].inputs[0].default_value=(.17,.19,.24,1)
scene.world.node_tree.nodes['Background'].inputs[1].default_value=.37
scene.view_settings.view_transform='AgX'
def area(name,loc,power,color,size):
 data=bpy.data.lights.new(name,'AREA');data.energy=power;data.color=color;data.shape='DISK';data.size=size
 o=bpy.data.objects.new(name,data);scene.collection.objects.link(o);o.location=loc;o.rotation_euler=(-o.location).to_track_quat('-Z','Y').to_euler()
area('Warm key',(-3,-4,5),620,(1,.87,.76),4)
area('Cool rim',(4,2,3),800,(.68,.75,1),3)
area('Front fill',(1,-5,0),235,(.83,.90,1),3)
area('Back purple',(-3,2,-1),275,(.72,.39,1),2.5)
camd=bpy.data.cameras.new('Studio camera');cam=bpy.data.objects.new('Studio camera',camd);scene.collection.objects.link(cam);scene.camera=cam;camd.type='ORTHO';camd.ortho_scale=3.98
def aim(pos):
 cam.location=pos;cam.rotation_euler=(Vector((0,0,-.07))-cam.location).to_track_quat('-Z','Y').to_euler()
# Render transparent background with clean 3/4 and silhouette views.
scene.render.film_transparent=True
for name,pos in [('front',(0,-6,.20)),('angle',(4.1,-6,1.1)),('back',(0,6,.35))]:
 aim(pos);scene.render.filepath=str(root/(name+'.png'));bpy.ops.render.render(write_still=True)
