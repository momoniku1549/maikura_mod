import bpy, json, pathlib, math
from mathutils import Vector, Quaternion
ROOT=pathlib.Path(__file__).resolve().parent
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
for data in list(bpy.data.materials):bpy.data.materials.remove(data)
img=bpy.data.images.load(str(ROOT/'Nightfall_Star_Dagger_Atlas.png'))
img.pack()
def material(name,emission):
    m=bpy.data.materials.new(name);m.use_nodes=True
    m.diffuse_color=(.30,.20,.48,1) if emission else (.76,.78,.85,1)
    tree=m.node_tree;bs=tree.nodes.get('Principled BSDF')
    tex=tree.nodes.new('ShaderNodeTexImage');tex.image=img;tex.interpolation='Closest';tex.location=(-380,140)
    tree.links.new(tex.outputs['Color'],bs.inputs['Base Color'])
    bs.inputs['Roughness'].default_value=.54 if not emission else .42
    bs.inputs['Metallic'].default_value=.25 if not emission else .05
    if emission:
        tree.links.new(tex.outputs['Color'],bs.inputs['Emission Color'])
        bs.inputs['Emission Strength'].default_value=.8
    return m
mats=[material('Nightfall / White silver + antique gold + black crystal',False),material('Nightfall / Sixfold faint violet accent',True)]
data=json.loads((ROOT/'star_dagger_geometry.json').read_text())
collection=bpy.data.collections.new('Nightfall • Astral Condensate')
bpy.context.scene.collection.children.link(collection)
def to_blender(p):return (p[0],-p[2],p[1])
meshes=[]
for name,faces in data.items():
    vs=[];polys=[];uvs=[];emis=[]
    for f in faces:
        # A triangle is encoded as a quad with its last vertex duplicated.
        n=3 if sum((a-b)**2 for a,b in zip(f['p'][2],f['p'][3]))<1e-14 else 4
        polys.append(tuple(range(len(vs),len(vs)+n)))
        vs.extend(to_blender(p) for p in f['p'][:n])
        uvs.extend([(u,1-v) for u,v in f['uv'][:n]])
        emis.append(f['em'])
    mesh=bpy.data.meshes.new(name);mesh.from_pydata(vs,[],polys);mesh.update()
    assert len(mesh.polygons)==len(emis)
    obj=bpy.data.objects.new(name,mesh);collection.objects.link(obj)
    for m in mats:mesh.materials.append(m)
    uv=mesh.uv_layers.new(name='Atlas')
    for i,t in enumerate(uvs):uv.data[i].uv=t
    for poly,e in zip(mesh.polygons,emis):poly.material_index=e;poly.use_smooth=False
    obj['geometry_origin']='Dagger grip midpoint, block units'
    meshes.append(obj)
for obj in meshes:obj.select_set(True)
bpy.context.view_layer.objects.active=meshes[0]
scene=bpy.context.scene
scene.unit_settings.system='METRIC';scene.unit_settings.scale_length=1
scene['model_note']='Static model concept. 1 unit = 1 Minecraft block. GLB Y-up. Six star rays and six seal gems have separate named objects.'
scene.world.color=(.18,.18,.18)
# Set viewport to an uncluttered view of model; atlas visible in solid texture mode.
for screen in bpy.data.screens:
    for area in screen.areas:
        if area.type=='VIEW_3D':
            space=area.spaces.active;space.shading.type='SOLID';space.shading.color_type='TEXTURE'
            space.shading.light='STUDIO';space.shading.studiolight_rotate_z=.3
            space.overlay.show_overlays=False
            region=space.region_3d
            # Camera aligned with broad face: view along +Y, Z up.
            region.view_rotation=Quaternion((1,0,0),math.pi/2)
            region.view_distance=1.8;region.view_location=Vector((0,0,.297));region.view_perspective='ORTHO'
bpy.ops.wm.save_as_mainfile(filepath=str(ROOT/'Nightfall_Star_Dagger.blend'))
# Export only the meshes, no preview lights or cameras.
bpy.ops.export_scene.gltf(filepath=str(ROOT/'Nightfall_Star_Dagger.glb'),export_format='GLB',use_selection=True,export_yup=True,export_apply=False,export_materials='EXPORT')
# Reload exported model to verify real geometry, materials, UVs, and size.
bpy.ops.object.select_all(action='SELECT');bpy.ops.object.delete(use_global=False)
bpy.ops.import_scene.gltf(filepath=str(ROOT/'Nightfall_Star_Dagger.glb'))
objs=[o for o in bpy.context.scene.objects if o.type=='MESH']
assert sum(o.name.startswith('Star_Ray_') for o in objs)==6, [o.name for o in objs]
assert sum(o.name.startswith('Seal_Crystal_') for o in objs)==6
assert all(o.data.uv_layers for o in objs)
points=[o.matrix_world@v.co for o in objs for v in o.data.vertices]
minp=[min(v[i] for v in points) for i in range(3)]
maxp=[max(v[i] for v in points) for i in range(3)]
length=maxp[2]-minp[2]
assert abs(length-1.046)<.001,length
triangles=sum(sum(len(p.vertices)-2 for p in o.data.polygons) for o in objs)
assert triangles>1000 and triangles<5000,triangles
print('VERIFIED GLB:',len(objs),'objects,',triangles,'triangles,',length,'block length; six named rays and gems + UVs.')
(ROOT/'validation.txt').write_text(f'GLB reimport PASS: {len(objs)} mesh objects; {triangles} triangles; {length:.4f} block length; six separate ray and gem groups; UVs on all meshes.\n')
