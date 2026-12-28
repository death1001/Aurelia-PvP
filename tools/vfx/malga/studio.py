"""Build an editable rigid-part studio master from the actual runtime cubes."""
import bpy, math, json, sys
from pathlib import Path
from mathutils import Vector, Matrix
root=Path(__file__).resolve().parents[3]
p=root/'gpt_gemini工作区/模组开发/malga'
a=p/'src/main/resources/assets/malga'
geo=json.loads((a/'geo/malga.geo.json').read_text())['minecraft:geometry'][0]
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
sc.render.engine='CYCLES'
sc.cycles.samples=10
sc.cycles.use_denoising=True
sc.render.resolution_percentage=100
sc.render.resolution_x=1320
sc.render.resolution_y=1120
sc.view_settings.view_transform='AgX'
sc.view_settings.look='AgX - Medium High Contrast'
sc.world=bpy.data.worlds.new('Dusk')
sc.world.color=(.14,.105,.14)
def material(name,cloth):
    mat=bpy.data.materials.new(name)
    mat.use_nodes=True
    nodes=mat.node_tree.nodes
    bs=nodes.get('Principled BSDF')
    bs.inputs['Metallic'].default_value=.08 if cloth else .58
    bs.inputs['Roughness'].default_value=.78 if cloth else .38
    for j,f in enumerate(['malga','malga_glowmask']):
        img=bpy.data.images.load(str(a/('textures/entity/'+f+'.png')),check_existing=True)
        img.pack()
        node=nodes.new('ShaderNodeTexImage')
        node.location=(-550,200-j*350)
        if j:
            # glTF ignores emissive texture alpha. Bake the mask in linear light.
            import numpy as np
            if not bpy.data.images.get('Ember RGB'):
                rgba=np.array(img.pixels[:],dtype=np.float32).reshape(-1,4)
                rgba[:,:3]*=rgba[:,3:]**(1/2.2)
                rgba[:,3]=1
                baked=bpy.data.images.new('Ember RGB',width=512,height=512,alpha=False)
                baked.pixels.foreach_set(rgba.ravel())
                baked.pack()
            img=bpy.data.images['Ember RGB']
        node.image=img
        node.interpolation='Closest'
        link=mat.node_tree.links.new
        if not j:link(node.outputs[0],bs.inputs['Base Color'])
        else:
            link(node.outputs[0],bs.inputs['Emission Color'])
            power=nodes.new('ShaderNodeMath')
            power.operation='MULTIPLY'
            power.location=(-260,-360)
            power.inputs[1].default_value=2.25
            link(node.outputs['Alpha'],power.inputs[0])
            link(power.outputs[0],bs.inputs['Emission Strength'])
    return mat
mats=[material('Fired iron',False),material('Damask',True)]
def pt(v):return Vector((v[0],v[2],v[1]))/16
groups={}
for bone in geo['bones']:
    name=bone['name']
    group=bpy.data.objects.new(name,None)
    sc.collection.objects.link(group)
    group.empty_display_size=.06
    groups[name]=group
    group.parent=groups.get(bone.get('parent'))
    center=pt(bone['pivot'])
    group.location=center-(pt(next(b['pivot'] for b in geo['bones'] if b['name']==bone['parent'])) if group.parent else Vector())
    for i,c in enumerate(bone['cubes']):
        x,y,z=c['pivot']
        R=Matrix.Rotation(math.radians(-c['rotation'][2]),3,'Z')
        assert not any(c['rotation'][:2])
        verts=[pt(R@Vector((sx*c['size'][0]/2,sy*c['size'][1]/2,sz*c['size'][2]/2))) for sz in (-1,1) for sy in (-1,1) for sx in (-1,1)]
        mesh=bpy.data.meshes.new(name+str(i))
        mesh.from_pydata(verts,[],[tuple(reversed(face)) for face in [(0,2,3,1),(4,5,7,6),(0,1,5,4),(2,6,7,3),(0,4,6,2),(1,3,7,5)]])
        uv=mesh.uv_layers.new()
        u,v=c['uv']['north']['uv']
        for j,loop in enumerate(uv.data):
            dx,dy=[(0,0),(0,60),(60,60),(60,0)][j%4]
            loop.uv=((u+dx)/512,1-(v+dy)/512)
        obj=bpy.data.objects.new(name+' · %02d'%i,mesh)
        sc.collection.objects.link(obj)
        obj.parent=group
        obj.location=pt(c['pivot'])-center
        mesh.materials.append(mats[int((u//64+8*(v//64))//4 in (6,7))])
        bevel=obj.modifiers.new('Edge polish','BEVEL')
        bevel.width=min(.011,min(c['size'])/90)
        bevel.segments=1
bpy.context.view_layer.update()
bpy.ops.export_scene.gltf(filepath=str(p/'art/Malga.glb'),export_format='GLB',export_apply=False,export_animations=False)
def face(o,where,target=(0,0,2.8)):
    o.location=where
    o.rotation_euler=(Vector(target)-Vector(where)).to_track_quat('-Z','Y').to_euler()
for loc,col,w,size in [((-4,-5,8),(1,.76,.53),1150,5),((4,-3,5),(.64,.72,1),670,4),((1,3,7),(1,.22,.06),1650,3),((-5,2,5),(1,.6,.23),780,3)]:
    bpy.ops.object.light_add(type='AREA')
    lamp=bpy.context.object
    face(lamp,loc)
    lamp.data.color=col
    lamp.data.energy=w
    lamp.data.shape='DISK'
    lamp.data.size=size
bpy.ops.mesh.primitive_plane_add(size=200,location=(0,0,-.002))
floor=bpy.data.materials.new('Basalt')
floor.diffuse_color=(.022,.014,.023,1)
bpy.context.object.data.materials.append(floor)
bpy.ops.object.camera_add()
sc.camera=bpy.context.object
sc.camera.data.type='ORTHO'
sc.camera.data.ortho_scale=7.75
face(sc.camera,(4,-15,5.2))
sc.render.filepath=str(p/'previews/Malga.png')
bpy.context.preferences.filepaths.save_version=0
bpy.ops.wm.save_as_mainfile(filepath=str(p/'art/Malga.blend'))
bpy.ops.render.render(write_still=True)


