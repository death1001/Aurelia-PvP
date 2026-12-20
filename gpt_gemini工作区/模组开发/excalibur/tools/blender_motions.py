"""Blender 4.x: build an editable neutral rig, or export saved actions back to game JSON."""
import argparse
import json
from pathlib import Path
import sys
import bpy
from mathutils import Matrix, Vector

# Rig contract and FK/IK authoring use the same generator and the supplied Epic Fight JAR.
sys.path.insert(0,str(Path(__file__).resolve().parent))
from export_motions import FIRST_TRACK_PRE, TARGET, rig

ACTIONS = ("wind_sweep", "avalon_guard", "avalon_riposte", "light_wave")
AXIS = Matrix(FIRST_TRACK_PRE.tolist())

def matrix(flat):
    return Matrix([flat[i:i+4] for i in range(0,16,4)])

def marker(name, bone, arm, points, faces, color):
    mesh=bpy.data.meshes.new(name); mesh.from_pydata(points, [], faces); mesh.update()
    o=bpy.data.objects.new(name,mesh); bpy.context.collection.objects.link(o)
    bpy.context.view_layer.update()
    o.parent=arm; o.parent_type='BONE'; o.parent_bone=bone
    # Blender parents to a bone tail; compensate so author vertices use the head.
    o.location=(0,-arm.data.bones[bone].length,0)
    mat=bpy.data.materials.get(name) or bpy.data.materials.new(name)
    mat.diffuse_color=color; o.data.materials.append(mat)

def box(name,bone,arm,ranges,color):
    x,y,z=ranges
    points=[(x[i], y[j], z[k]) for k in range(2) for j in range(2) for i in range(2)]
    marker(name,bone,arm,points,[(0,2,3,1),(4,5,7,6),(0,1,5,4),(2,6,7,3),(0,4,6,2),(1,3,7,5)],color)

def build(path,jar):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    data=rig(jar)
    arm=bpy.data.objects.new("Excalibur — editable BIPED preview",bpy.data.armatures.new("BIPED"))
    arm.show_in_front=True; bpy.context.collection.objects.link(arm)
    bpy.context.view_layer.objects.active=arm; arm.select_set(True); bpy.ops.object.mode_set(mode='EDIT')
    world={}
    for n,(parent,local) in data.items():
        l=Matrix(local.tolist())
        world[n]=AXIS@l if parent is None else world[parent]@l
        b=arm.data.edit_bones.new(n);b.head=(0,0,0);b.tail=(0,.12,0)
        if parent is not None:b.parent=arm.data.edit_bones[parent]
        b.matrix=world[n]
    bpy.ops.object.mode_set(mode='OBJECT')
    arm.animation_data_create()
    scene=bpy.context.scene;scene.render.fps=20;scene.render.fps_base=1
    for name in ACTIONS:
        clip=json.loads((TARGET/(name+".json")).read_text())["animation"]
        action=bpy.data.actions.new(name);action.use_fake_user=True
        action["game_cue_frame"]=11 if name=="light_wave" else 1
        arm.animation_data.action=action
        for k,track in enumerate(clip):
            name_bone=track["name"]; bone=arm.pose.bones[name_bone];bone.rotation_mode='QUATERNION'
            bind=Matrix(data[name_bone][1].tolist()).inverted()
            previous=None
            for t, m in zip(track["time"],track["transform"]):
                local=AXIS.inverted()@matrix(m) if k==0 else matrix(m)
                loc,q,scale=(bind@local).decompose()
                if previous is not None and previous.dot(q)<0:q.negate()
                previous=q.copy()
                f=t*20+1;bone.location=loc;bone.rotation_quaternion=q;bone.scale=scale
                for prop in ("location","rotation_quaternion","scale"):bone.keyframe_insert(prop,frame=f,group=name_bone)
        for fc in action.fcurves:
            for p in fc.keyframe_points:p.interpolation='LINEAR'
    blue=(.10,.20,.39,1);steel=(.55,.68,.82,1);gold=(.89,.55,.10,1);linen=(.33,.44,.60,1)
    box("Chest","Chest",arm,((-.27,.27),(0,.39),(-.14,.14)),blue)
    box("Head","Head",arm,((-.15,.15),(0,.25),(-.15,.15)),linen)
    box("Hips","Torso",arm,((-.24,.24),(-.08,.29),(-.135,.135)),blue)
    for s in "RL":
        for n,y,c in [("Arm",.29,steel),("Hand",.26,linen),("Thigh",.37,blue),("Leg",.34,steel)]:
            box(n+" "+s,n+"_"+s,arm,((-.088,.088),(0,y),(-.091,.091)),c)
    box("Sword grip","Tool_R",arm,((-.038,.038),(-.085,.13),(-.038,.038)),blue)
    box("Sword guard","Tool_R",arm,((-.15,.15),(.10,.16),(-.048,.048)),gold)
    blade=[(-.073,.14,-.023),(.073,.14,-.023),(.045,.89,-.014),(0,1.05,-.002),(-.045,.89,-.014)]
    pts=blade+[(x,y,-z) for x,y,z in blade]
    marker("Sword blade","Tool_R",arm,pts,[(0,1,2,3,4),(9,8,7,6,5)]+[(i,(i+1)%5,(i+1)%5+5,i+5) for i in range(5)],steel)
    arm.animation_data.action=bpy.data.actions["light_wave"]
    scene.frame_start=1;scene.frame_end=22;scene.frame_set(11)
    for screen in bpy.data.screens:
        for area in screen.areas:
            if area.type=="VIEW_3D":
                region=area.spaces.active.region_3d
                region.view_location=(0,0,1);region.view_distance=4
    bpy.ops.wm.save_as_mainfile(filepath=str(Path(path).resolve()))

def emit(directory,jar):
    data=rig(jar)
    arm=next(o for o in bpy.context.scene.objects if o.type=="ARMATURE" and o.data.name=="BIPED")
    directory=Path(directory);directory.mkdir(parents=True,exist_ok=True)
    scene=bpy.context.scene
    for name in ACTIONS:
        action=bpy.data.actions[name]; arm.animation_data.action=action
        ref=json.loads((TARGET/(name+".json")).read_text())["animation"]
        tracks=[]
        for k,track in enumerate(ref):
            bone=arm.pose.bones[track["name"]]
            bind=Matrix(data[bone.name][1].tolist())
            prefix=bone.path_from_id()
            frames=sorted({round(p.co.x,4) for fc in action.fcurves if fc.data_path.startswith(prefix) for p in fc.keyframe_points})
            assert frames and frames[0]==1,name
            matrices=[]
            for frame in frames:
                scene.frame_set(int(frame),subframe=frame%1)
                m=bind@bone.matrix_basis
                if k==0:m=AXIS@m
                matrices.append([round(float(v),6) for row in m for v in row])
            tracks.append({"name":bone.name, "time":[round((f-1)/20,6) for f in frames], "transform":matrices})
        if name=="light_wave":
            assert any(.5 in t["time"] for t in tracks), "C release frame 11 removed"
        (directory/(name+".json")).write_text(json.dumps({"animation":tracks},separators=(",",":"))+"\n")
        print("Exported",name,len(tracks))

p=argparse.ArgumentParser();p.add_argument("mode",choices=["build","export"]);p.add_argument("jar");p.add_argument("path")
a=p.parse_args(sys.argv[sys.argv.index("--")+1:])
if a.mode=="build":build(a.path,a.jar)
else:emit(a.path,a.jar)
