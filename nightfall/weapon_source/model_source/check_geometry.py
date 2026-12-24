import bpy
from mathutils.bvhtree import BVHTree
from mathutils import Vector
import math,itertools
scene=bpy.context.scene
objs={n:bpy.data.objects[n] for n in ['Core / Violet','Housing / Metal','Housing / Violet']+['Shard_%02d / Violet'%i for i in range(6)]}
def tree(ob):
 return BVHTree.FromPolygons([ob.matrix_world@v.co for v in ob.data.vertices],[tuple(p.vertices) for p in ob.data.polygons],all_triangles=False,epsilon=.0005)
hits={}
for f in range(1,122):
 scene.frame_set(f)
 b={n:tree(o) for n,o in objs.items()}
 for n,m in itertools.combinations(b,2):
  if not ('Shard' in n or 'Shard' in m or ('Core' in n and 'Housing' in m)):continue
  if b[n].overlap(b[m]):hits[(n,m)]=hits.get((n,m),0)+1
print('INTERSECTIONS:',hits)
if hits:raise RuntimeError('Intersections among floating core, chips and housing')
print('PASS: all 121 animation frames separate crystal pieces and housing')
