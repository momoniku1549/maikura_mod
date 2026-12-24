import bpy,json,math,shutil
from pathlib import Path
from mathutils import Vector,Euler
D=Path(__file__).parent; OUT=D.parent
old=json.loads((D/'hood_clasp_mirrored.json').read_text())
cloth=json.loads((OUT/'mantle_mesh.json').read_text())

bpy.ops.object.select_all(action='SELECT');bpy.ops.object.delete(use_global=False)
for mat in list(bpy.data.materials):bpy.data.materials.remove(mat)
def coord(v): return Vector((v[0],v[2],v[1]))
def texmat(name,path):
    m=bpy.data.materials.new(name);m.use_nodes=True
    nd=m.node_tree.nodes;bs=nd.get('Principled BSDF');bs.inputs['Roughness'].default_value=.91
    tex=nd.new('ShaderNodeTexImage');tex.image=bpy.data.images.load(str(path),check_existing=True);tex.interpolation='Closest'
    m.node_tree.links.new(tex.outputs['Color'],bs.inputs['Base Color'])
    # Double-sided exported cloth, rendered as actual fabric rather than solid armor.
    m.use_backface_culling=False
    return m
mat=texmat('Navy woven cloth - one surface',OUT/'mantle_weave.png')
oldmat=texmat('Mirrored brass fastening',OUT/'hood_and_clasp.png')
hoodmat=texmat('Sewn hood - one surface',OUT/'hood_weave.png')
coll=bpy.data.collections.new('MANTLE | editable armor');bpy.context.scene.collection.children.link(coll)
model=[]
def empty(n,p):
    ob=bpy.data.objects.new(n,None);coll.objects.link(ob);ob.location=coord(p);ob.empty_display_type='PLAIN_AXES';ob.empty_display_size=.6
    model.append(ob);return ob
head=empty('armorHead',(0,24,0))
body=empty('armorBody',(0,24,0))
# Keep four exact mirrored clasp cubes. Hood is a separate continuous surface.
defs={b['name']:b for b in old['bones']}
face_axes=[('north',(0,3,2,1)),('south',(4,5,6,7)),('west',(0,4,7,3)),('east',(1,2,6,5)),('up',(3,7,6,2)),('down',(0,1,5,4))]
def cube(c):
    x,y,z=c['from'];a,b,d=c['to']
    vert=[(x,y,z),(a,y,z),(a,b,z),(x,b,z),(x,y,d),(a,y,d),(a,b,d),(x,b,d)]
    pv=Vector(c['pivot']);rotation=Euler([math.radians(i) for i in c['rotation']],'XYZ').to_matrix()
    parent=head if c['bone']=='armorHead' else body
    delta=Vector((0,0,0))
    vs=[coord(rotation@(Vector(v)-pv)+pv+delta)-parent.location for v in vert]
    polys=[tuple(reversed(ids)) for _,ids in face_axes]
    mesh=bpy.data.meshes.new(c['name']);mesh.from_pydata(vs,[],polys);mesh.update()
    ob=bpy.data.objects.new(c['name'],mesh);coll.objects.link(ob);ob.parent=parent;ob.data.materials.append(oldmat);model.append(ob)
    uv=mesh.uv_layers.new(name='UVMap')
    for poly,(face,_) in zip(mesh.polygons,face_axes):
        x0,y0,x1,y1=c['uv'][face]
        for loop_id in poly.loop_indices:
            vi=mesh.loops[loop_id].vertex_index;X,Y,Z=vert[vi]
            if face=='north':u=(X-x)/(a-x);v=(b-Y)/(b-y)
            elif face=='south':u=(a-X)/(a-x);v=(b-Y)/(b-y)
            elif face=='east':u=(Z-z)/(d-z);v=(b-Y)/(b-y)
            elif face=='west':u=(d-Z)/(d-z);v=(b-Y)/(b-y)
            elif face=='up':u=(X-x)/(a-x);v=(Z-z)/(d-z)
            else:u=(X-x)/(a-x);v=(d-Z)/(d-z)
            uv.data[loop_id].uv=((x0+u*(x1-x0))/old['size'],1-(y0+v*(y1-y0))/old['size'])
for c in old['cubes']:
    if c['name'].startswith('right_shoulder_clasp'):cube(c)
hood=json.loads((OUT/'hood_mesh.json').read_text())
hm=bpy.data.meshes.new('Sewn_Hood_Surface')
hm.from_pydata([coord(v)-head.location for v in hood['vertices']],[],[list(reversed(f)) for f in hood['faces']]);hm.update()
ho=bpy.data.objects.new('Hood_Continuous_Sewn_Fabric',hm);coll.objects.link(ho);model.append(ho)
# Editable dual-weight rig: matches the Java hood collar's linear blend.
arm=bpy.data.armatures.new('Hood head-body seam rig')
rig=bpy.data.objects.new('Hood_Seam_Rig',arm);coll.objects.link(rig);rig.location=head.location
model.append(rig)
bpy.ops.object.select_all(action='DESELECT');rig.select_set(True);bpy.context.view_layer.objects.active=rig
bpy.ops.object.mode_set(mode='EDIT')
for name,tail in [('Hood_Head',(0,0,8)),('Hood_Body',(0,0,-8))]:
    bone=arm.edit_bones.new(name);bone.head=(0,0,0);bone.tail=tail
bpy.ops.object.mode_set(mode='OBJECT')
ho.parent=rig
mod=ho.modifiers.new('Continuous neckline skin','ARMATURE');mod.object=rig
hg=ho.vertex_groups.new(name='Hood_Head');bg=ho.vertex_groups.new(name='Hood_Body')
for i,w in enumerate(hood['headWeights']):
    if w>0:hg.add([i],w,'REPLACE')
    if w<1:bg.add([i],1-w,'REPLACE')
ho['notes']='Head follows upper hood; body anchors the bottom neckline. Middle ring interpolates both.' 
hm.materials.append(hoodmat)
huv=hm.uv_layers.new(name='Hood_UV')
for loop in hm.loops:
    u,v=hood['uv'][loop.vertex_index];huv.data[loop.index].uv=(u,1-v)
for poly in hm.polygons:poly.use_smooth=True
verts=[coord(p)-body.location for p in cloth['vertices']]
m=bpy.data.meshes.new('Continuous_Mantle_Surface')
m.from_pydata(verts,[],[list(reversed(f)) for f in cloth['faces']]);m.update()
ob=bpy.data.objects.new('Mantle_Fabric_One_Continuous_Sheet',m);coll.objects.link(ob);ob.parent=body;model.append(ob)
m.materials.append(mat)
for p in m.polygons:p.use_smooth=True
uv=m.uv_layers.new(name='Fabric_UV')
for loop in m.loops:
    u,v=cloth['uv'][loop.vertex_index];uv.data[loop.index].uv=(u,1-v)
basis=ob.shape_key_add(name='Basis')
for n,vs in cloth['poses'].items():
    if n=='Rest':continue
    k=ob.shape_key_add(name=n)
    for p,v in zip(k.data,vs):p.co=coord(v)-body.location
# Add edit-friendly rear pitch shape keys using the same rigid-hinge formula
# as the Minecraft renderer, with no wind ripple in these reference shapes.
for n,angle in [('CapeWalk',15.168),('CapeSprint',28.44),('CapeJump',11.139),('CapeFall',18.17)]:
    k=ob.shape_key_add(name=n)
    for i,(point,v) in enumerate(zip(k.data,cloth['vertices'])):
        x,y,z=v
        if cloth['rear'][i]>0:
            t=max(0,min(1,(cloth['hingeY']-y)/21.65))
            a=math.radians(cloth['rear'][i]*angle*(.91+.09*t));down=cloth['hingeY']-y;pivot=cloth['hingeDepth'][i];depth=z-pivot
            y=max(1.35,cloth['hingeY']-down*math.cos(a)+depth*math.sin(a))
            z=pivot+down*math.sin(a)+depth*math.cos(a)
        point.co=coord((x,y,z))-body.location
ob['notes']='Mirrored selected asymmetric silhouette and original hem; one seamless cloth with weighted side/back drape, no side slits.'
# Export armor only; GLB includes the four morph targets and texture.
bpy.ops.object.select_all(action='DESELECT')
for obj in model:obj.select_set(True)
bpy.context.view_layer.objects.active=ob
bpy.ops.export_scene.gltf(filepath=str(OUT/'Continuous_Hooded_Mantle.glb'),export_format='GLB',use_selection=True,
                         export_apply=False,export_animations=False,export_morph=True)
# Mannequin for verification and preview, not exported.
def simple_material(name,col):
    m=bpy.data.materials.new(name);m.diffuse_color=(*col,1);m.use_nodes=True
    n=m.node_tree.nodes.get('Principled BSDF');n.inputs['Base Color'].default_value=(*col,1);n.inputs['Roughness'].default_value=.78
    return m
skin=simple_material('Mannequin skin',(.56,.43,.32));shirt=simple_material('Neutral shirt',(.13,.145,.18));pants=simple_material('Neutral trousers',(.085,.095,.11));boots=simple_material('Neutral boots',(.045,.048,.055));eyes=simple_material('Eyes',(.044,.063,.09));hair=simple_material('Hair',(.13,.10,.08))
man=bpy.data.collections.new('REFERENCE | player mannequin');bpy.context.scene.collection.children.link(man)
def move_to(o,c):
    for co in list(o.users_collection):co.objects.unlink(o)
    c.objects.link(o)
def raw_box(name,f,t,mat,parent=None):
    pos=coord([(a+b)/2 for a,b in zip(f,t)]);scale=coord([(b-a)/2 for a,b in zip(f,t)])
    bpy.ops.mesh.primitive_cube_add(size=2,location=pos);o=bpy.context.object;o.name=name;o.scale=scale;o.data.materials.append(mat)
    move_to(o,man)
    if parent is not None:o.parent=parent;o.location=pos-parent.location
    return o
def joint(n,p):
    o=bpy.data.objects.new(n,None);man.objects.link(o);o.location=coord(p);return o
raw_box('Head',(-4,24,-4),(4,32,4),skin)
raw_box('Torso',(-4,12,-2),(4,24,2),shirt)
raw_box('Fringe',(-4,30.3,-4.04),(4,32,-3.92),hair)
raw_box('Fringe side',(-4,28.9,-4.05),(-2.8,31.2,-3.94),hair)
arms=[];legs=[]
for sg in [-1,1]:
    a,b=sorted([sg*1.1,sg*2.5]);raw_box('Eye',(a,28.1,-4.065),(b,29,-4.02),eyes)
    l,h=sorted([sg*4,sg*8])
    arm=joint('Arm_'+str(sg),(sg*5,22,0));arms.append(arm)
    raw_box('Sleeve',(l,14,-2),(h,24,2),shirt,arm)
    raw_box('Hand',(l,12,-2),(h,14,2),skin,arm)
    l,h=sorted([sg*.025,sg*4])
    leg=joint('Leg_'+str(sg),(sg*2,12,0));legs.append(leg)
    raw_box('Leg',(l,1.75,-2),(h,12,2),pants,leg)
    raw_box('Boot',(l,0,-2.25),(h,1.75,2),boots,leg)
def pose(name,cape=None):
    for k in ob.data.shape_keys.key_blocks:
        if k.name!='Basis':k.value=1 if k.name in (name,cape) else 0
    p=cloth['pose_parameters'][name]
    # Geo YZ plane -> Blender depth/height swaps. Rotation X sign flips.
    for idx,(j,a) in enumerate(zip(arms,p['arm'])):
        j.rotation_euler.x=-math.radians(a)
        # Emulate runtime: keep right hand visible, hide only fully covered left arm.
        for child in j.children:child.hide_render=(idx==1)
    for j,a in zip(legs,p['leg']):j.rotation_euler.x=-math.radians(a)
    bpy.context.view_layer.update()
# Neutral studio with brighter diffuse light than the previous poster: inspect folds.
floor=simple_material('Studio floor',(.10,.123,.16))
bpy.ops.mesh.primitive_plane_add(size=2000,location=(0,0,-.03));bpy.context.object.data.materials.append(floor)
world=bpy.context.scene.world;world.use_nodes=True;world.node_tree.nodes.get('Background').inputs[0].default_value=(.23,.29,.38,1);world.node_tree.nodes.get('Background').inputs[1].default_value=.65
def light(n,pos,power,size,color):
    bpy.ops.object.light_add(type='AREA',location=pos);o=bpy.context.object;o.name=n;o.data.energy=power;o.data.shape='DISK';o.data.size=size;o.data.color=color
    o.rotation_euler=(Vector((0,0,17))-o.location).to_track_quat('-Z','Y').to_euler()
light('Key',(11,-28,48),18500,25,(.98,.94,.89))
light('Fill',(-24,-4,27),13500,26,(.80,.89,1))
light('Back',(15,26,38),20500,22,(.73,.82,1))
light('Rear fill',(-20,28,22),10000,22,(.80,.88,1))
bpy.ops.object.camera_add();ca=bpy.context.object;ca.data.type='ORTHO';ca.data.ortho_scale=41.5
sc=bpy.context.scene;sc.camera=ca;sc.render.engine='CYCLES';sc.cycles.samples=24;sc.cycles.use_denoising=False
sc.render.resolution_x=430;sc.render.resolution_y=530;sc.render.resolution_percentage=100
# Set colors bright enough to inspect the silhouette; retain a dark navy textile.
sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast'
def frame(name,loc,state,cape=None):
    pose(state,cape)
    ca.location=loc;ca.rotation_euler=(Vector((0,0,17.2))-ca.location).to_track_quat('-Z','Y').to_euler()
    sc.render.filepath=str(OUT/(name+'.png'));bpy.ops.render.render(write_still=True)
frame('front_rest',(1,-105,23),'Rest')
frame('clasp_side',(-64,-95,25),'Rest')
frame('back_rest',(-20,105,27),'Rest')
frame('back_sprint',(-33,105,28),'Sprint','CapeSprint')
frame('side_sprint',(105,15,27),'Sprint','CapeSprint')
frame('front_sprint',(20,-105,24),'Sprint','CapeSprint')
frame('back_jump',(-35,105,27),'Rest','CapeJump')
pose('Rest')
ca.data.ortho_scale=18
ca.location=(-28,-95,33);ca.rotation_euler=(Vector((0,0,29))-ca.location).to_track_quat('-Z','Y').to_euler()
sc.render.filepath=str(OUT/'hood_detail.png');bpy.ops.render.render(write_still=True)
ca.data.ortho_scale=16
ca.location=(0,105,28);ca.rotation_euler=(Vector((0,0,25.5))-ca.location).to_track_quat('-Z','Y').to_euler()
sc.render.filepath=str(OUT/'hood_seam_back.png');bpy.ops.render.render(write_still=True)
rig.pose.bones['Hood_Head'].rotation_mode='XYZ'
rig.pose.bones['Hood_Head'].rotation_euler.y=math.radians(40)
# mannequin head and face pieces follow the same yaw about neck
from mathutils import Matrix
pivot=Vector((0,0,24));yaw=Matrix.Translation(pivot) @ Matrix.Rotation(math.radians(40),4,'Z') @ Matrix.Translation(-pivot)
turn=[o for o in man.objects if o.name=='Head' or o.name.startswith(('Fringe','Eye'))]
saved=[o.matrix_world.copy() for o in turn]
for o,m0 in zip(turn,saved):o.matrix_world=yaw@m0
bpy.context.view_layer.update()
sc.render.filepath=str(OUT/'hood_seam_turn.png');bpy.ops.render.render(write_still=True)
rig.pose.bones['Hood_Head'].rotation_euler.y=0
for o,m0 in zip(turn,saved):o.matrix_world=m0
bpy.context.view_layer.update()
ca.data.ortho_scale=41.5
# Save editable cloth, hood, preview mannequin and shape keys with packed texture assets.
pose('Rest');ca.location=(42,-105,26);ca.rotation_euler=(Vector((0,0,17.2))-ca.location).to_track_quat('-Z','Y').to_euler()
bpy.ops.object.select_all(action='DESELECT');ob.select_set(True);bpy.context.view_layer.objects.active=ob
bpy.ops.file.pack_all()
bpy.ops.wm.save_as_mainfile(filepath=str(OUT/'Continuous_Hooded_Mantle.blend'))
