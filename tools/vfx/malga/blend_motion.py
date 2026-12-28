"""Run with blender_run.py --blend .../Malga.blend after the studio export."""
import bpy,json,math
from pathlib import Path
from mathutils import Matrix,Vector,Euler
p=Path(__file__).resolve().parents[3]/'gpt_gemini工作区/模组开发/malga'
a=p/'src/main/resources/assets/malga'
clips=json.loads((a/'animations/malga.animation.json').read_bytes())['animations']
marks=json.loads((a/'motion.json').read_bytes())
sc=bpy.context.scene
sc.render.fps=20
sc.frame_start=1
sc.camera.data.ortho_scale=10.5
sc.timeline_markers.clear()
frame=1
order=[]
for name,clip in clips.items():
    short=name.split('.')[-1]
    sc.timeline_markers.new(short,frame=frame)
    for t in marks[short]['events']:sc.timeline_markers.new(short+' @ '+str(t),frame=frame+t)
    T=marks[short]['duration']
    order.append([short,frame,frame+T])
    frame+=T+1
sc.frame_end=frame-1
swap=Matrix(((1,0,0),(0,0,1),(0,1,0)))
bones=json.loads((a/'geo/malga.geo.json').read_bytes())['minecraft:geometry'][0]['bones']
P={b['name']:Vector(b['pivot']) for b in bones}
for bone in bones:
    joint=bone['name']
    ob=bpy.data.objects[joint]
    ob.animation_data_clear()
    if not any(joint in c['bones'] for c in clips.values()):continue
    origin=swap@(P[joint]-P.get(bone.get('parent'),Vector()))/16
    ob.rotation_mode='QUATERNION'
    ob.animation_data_create()
    act=bpy.data.actions.new('Malga • '+joint)
    ob.animation_data.action=act
    frames=[]
    last=None
    for short,first,end in order:
        data=clips['animation.malga.'+short]['bones'].get(joint,{})
        for index in range(first,end+1):
            key=str((index-first)/20)
            x,y,z=data.get('rotation',{}).get(key,(0,0,0))
            R=Euler(tuple(map(math.radians,(-x,y,-z))),'XYZ').to_matrix()
            q=(swap@R@swap).to_quaternion()
            if last and last.dot(q)<0:q.negate()
            last=q
            loc=origin+swap@Vector(data.get('position',{}).get(key,(0,0,0)))/16
            frames.append((*loc,*q))
    for i,values in enumerate(zip(*frames)):
        if i<3 and max(values)-min(values)<1e-6:continue
        fc=act.fcurves.new('location' if i<3 else 'rotation_quaternion',index=i if i<3 else i-3)
        fc.keyframe_points.add(len(values))
        fc.keyframe_points.foreach_set('co',[v for pair in enumerate(values,1) for v in pair])
        for k in fc.keyframe_points:k.interpolation='LINEAR'
        fc.update()
sc.frame_set(1)
bpy.context.preferences.filepaths.save_version=0
bpy.ops.wm.save_as_mainfile(filepath=str(p/'art/Malga.blend'))
print('EDITABLE',sc.frame_end,'frames',len(order),'clips',len(bpy.data.actions),'actions')
