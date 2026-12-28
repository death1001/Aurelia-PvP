"""Run via blender_run.py. Local +Z up mapped to Minecraft +Y, signed coordinates."""
import bpy,sys,math,json
from mathutils import Vector,noise
from pathlib import Path
project=Path(sys.argv[sys.argv.index('--')+1]).resolve()
out=project/'src/main/resources/assets/malga/star'
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.context.preferences.filepaths.save_version=0
for level,label in [(3,'distant'),(4,'near')]:
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=level,radius=1)
    obj=bpy.context.object
    obj.name='Eclipse basalt · '+label
    mesh=obj.data
    for v in mesh.vertices:
        d=v.co.normalized()
        scale=.98+.082*noise.noise(d*3.5)+.036*noise.noise(d*13)
        v.co=d*scale
    mesh.update()
    assert len(mesh.polygons)==(320 if level==3 else 1280) and all(.84<v.co.length<1.12 for v in mesh.vertices)
    verts=[[round(x,6) for x in (v.co.x,v.co.z,-v.co.y)] for v in mesh.vertices]
    tris=[list(p.vertices) for p in mesh.polygons]
    assert all(len(f)==3 for f in tris)
    (out/(label+'.json')).write_text(json.dumps([verts,tris],separators=(',',':')))
    obj.hide_set(level==3)
    obj.hide_render=level==3
    print(label,len(verts),len(tris))
bpy.ops.mesh.primitive_torus_add(major_radius=1,minor_radius=.041,major_segments=96,minor_segments=8,location=(0,0,1.4))
bpy.context.object.name='Rift · orbital guide'
bpy.ops.wm.save_as_mainfile(filepath=str(project/'art/star/Inferno.blend'))
