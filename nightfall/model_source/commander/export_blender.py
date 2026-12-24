import bpy, json, pathlib, math
from mathutils import Vector, Quaternion
ROOT=pathlib.Path(__file__).resolve().parent
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
for m in list(bpy.data.materials): bpy.data.materials.remove(m)
img=bpy.data.images.load(str(ROOT/'Noir_Commander_Atlas.png'))
img.pack()
mat=bpy.data.materials.new('Noir Commander / pixel cloth atlas')
mat.use_nodes=True
tree=mat.node_tree; bs=tree.nodes.get('Principled BSDF')
tex=tree.nodes.new('ShaderNodeTexImage')
tex.image=img; tex.interpolation='Closest'; tex.location=(-380,140)
tree.links.new(tex.outputs['Color'],bs.inputs['Base Color'])
bs.inputs['Roughness'].default_value=.95
bs.inputs['Metallic'].default_value=0
mat.diffuse_color=(.12,.10,.18,1)
mat.use_backface_culling=False
data=json.loads((ROOT/'Noir_Commander_Geometry.json').read_text())
parts=json.loads((ROOT/'Noir_Commander_Parts.json').read_text())
collections={}
for name in ['Wearable_Clothing','Preview_Mannequin']:
    c=bpy.data.collections.new(name)
    bpy.context.scene.collection.children.link(c)
    collections[name]=c
def to_blender(p): return Vector((p[0],-p[2],p[1]))
def pivot_key(name):
    n=name.removeprefix('Mannequin_')
    for k in ['Arm_L','Arm_R','Leg_L','Leg_R','Foot_L','Foot_R','Head','Skirt']:
        if n.startswith(k): return k
    if n in parts['pivots']: return n
    return 'Body'
meshes=[]
for name,faces in data.items():
    k=pivot_key(name)
    origin=to_blender([v/16 for v in parts['pivots'][k]])
    vs=[];polys=[];uvs=[]
    for f in faces:
        n=3 if sum((a-b)**2 for a,b in zip(f['p'][2],f['p'][3]))<1e-14 else 4
        polys.append(tuple(range(len(vs),len(vs)+n)))
        vs.extend(to_blender(p)-origin for p in f['p'][:n])
        uvs.extend([(u,1-v) for u,v in f['uv'][:n]])
    mesh=bpy.data.meshes.new(name)
    mesh.from_pydata(vs,[],polys);mesh.update()
    assert len(mesh.polygons)==len(faces)
    obj=bpy.data.objects.new(name,mesh)
    collections['Preview_Mannequin' if name.startswith('Mannequin_') else 'Wearable_Clothing'].objects.link(obj)
    obj.location=origin; obj['pivot_group']=k
    mesh.materials.append(mat)
    uv=mesh.uv_layers.new(name='Atlas')
    for i,t in enumerate(uvs): uv.data[i].uv=t
    for p in mesh.polygons: p.use_smooth=False
    meshes.append(obj)
bpy.context.view_layer.update()
scene=bpy.context.scene
scene.unit_settings.system='METRIC'
scene.unit_settings.scale_length=1
scene['model_note']='Original static outfit concept; slim Alex proportions. 1 unit = 1 Minecraft block. Separate cape, limb and hat groups; unrigged.'
scene.world.color=(.18,.18,.18)
for screen in bpy.data.screens:
    for area in screen.areas:
        if area.type=='VIEW_3D':
            space=area.spaces.active;space.shading.type='SOLID';space.shading.color_type='TEXTURE'
            space.shading.light='STUDIO';space.overlay.show_overlays=False
            region=space.region_3d
            region.view_rotation=Quaternion((1,0,0),math.pi/2)
            region.view_distance=4.0;region.view_location=Vector((0,0,1.13));region.view_perspective='ORTHO'
bpy.ops.object.select_all(action='DESELECT')
bpy.ops.wm.save_as_mainfile(filepath=str(ROOT/'Noir_Commander_DrapedMantle_v0.17.blend'))
for clothing_only,file in [(False,'Noir_Commander_DrapedMantle_v0.17.glb'),(True,'Noir_Commander_DrapedMantle_Clothing_v0.17.glb')]:
    bpy.ops.object.select_all(action='DESELECT')
    for obj in meshes:
        obj.select_set(not clothing_only or not obj.name.startswith('Mannequin_'))
    bpy.ops.export_scene.gltf(filepath=str(ROOT/file),export_format='GLB',use_selection=True,export_yup=True,export_apply=False,export_materials='EXPORT',export_extras=True)
    bpy.ops.object.select_all(action='DESELECT')
# Reimport each GLB and check topology, materials, textures and scale.
report=[]
for clothing_only,file in [(False,'Noir_Commander_DrapedMantle_v0.17.glb'),(True,'Noir_Commander_DrapedMantle_Clothing_v0.17.glb')]:
    bpy.ops.object.select_all(action='SELECT')
    bpy.ops.object.delete(use_global=False)
    # Remove unreferenced names before import to preserve exact group names.
    for mesh in list(bpy.data.meshes):
        if mesh.users==0: bpy.data.meshes.remove(mesh)
    bpy.ops.import_scene.gltf(filepath=str(ROOT/file))
    objs=[o for o in bpy.context.scene.objects if o.type=='MESH']
    expected={n for n in data if not clothing_only or not n.startswith('Mannequin_')}
    assert {o.name for o in objs}==expected
    assert all(o.data.uv_layers and o.data.materials for o in objs)
    assert all(any(n.type=='TEX_IMAGE' and n.image is not None for n in o.data.materials[0].node_tree.nodes) for o in objs)
    points=[o.matrix_world@v.co for o in objs for v in o.data.vertices]
    assert all(math.isfinite(i) for p in points for i in p)
    bounds=[(min(p[i] for p in points),max(p[i] for p in points)) for i in range(3)]
    height=bounds[2][1]-bounds[2][0]
    assert 2.05<height<2.6,height
    triangles=sum(sum(len(p.vertices)-2 for p in o.data.polygons) for o in objs)
    line=f'{file}: GLB reimport PASS — {len(objs)} mesh groups, {triangles} triangles, height {height:.3f} blocks; all group names, UVs, textures present.'
    print(line);report.append(line)
(ROOT/'validation.txt').write_text('\n'.join(report)+'\n',encoding='utf8')
