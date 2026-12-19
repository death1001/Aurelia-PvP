#!/usr/bin/env python3
"""Deterministic two-bone IK export for the installed Epic Fight BIPED rig."""
import argparse
import json
import math
import zipfile
from pathlib import Path
import numpy as np

BASE = Path(__file__).resolve().parents[1]
TARGET = BASE / "src/main/resources/assets/excalibur/animmodels/animations/biped/excalibur"
UP = np.array([0., 1., 0.])
FRONT = np.array([0., 0., 1.])
# EF JSON loader applies its Blender→game X −90° basis to the first recognized
# matrix track, even without Root. Precompensate the first upper-body track only.
FIRST_TRACK_PRE = np.array([[1,0,0,0],[0,0,-1,0],[0,1,0,0],[0,0,0,1]])

def unit(v):
    length = np.linalg.norm(v)
    if length < 1e-7:
        raise ValueError("Degenerate direction")
    return v / length

def rotation(x, y, z):
    a,b,c = np.radians([x,y,z])
    ca,cb,cc = np.cos([a,b,c])
    sa,sb,sc = np.sin([a,b,c])
    return (np.array([[cc,-sc,0],[sc,cc,0],[0,0,1]]) @
            np.array([[cb,0,sb],[0,1,0],[-sb,0,cb]]) @
            np.array([[1,0,0],[0,ca,-sa],[0,sa,ca]]))

def basis(y, x_hint):
    y = unit(y)
    x = unit(x_hint - y * np.dot(x_hint, y))
    return np.column_stack([x, y, np.cross(x, y)])

def rig(jar):
    with zipfile.ZipFile(jar) as z:
        raw = json.loads(z.read("assets/epicfight/animmodels/entity/biped.json"))
    data = {}
    def visit(node, parent):
        m = np.asarray(node["transform"]).reshape(4,4)
        u, _, v = np.linalg.svd(m[:3,:3])
        m[:3,:3] = u@v
        data[node["name"]] = (parent, m)
        for child in node.get("children", []):
            visit(child,node["name"])
    visit(raw["armature"]["hierarchy"][0],None)
    return data

def make_pose(rest, pose):
    tick, tx, ty, tz, wr, wl, blade = pose
    local={bone : mat.copy() for bone, (_, mat) in rest.items()}
    local["Torso"][:3,:3] = rotation(tx,ty,tz)
    world = {"Root": np.eye(4)}
    for bone,(par,m) in rest.items():
        if bone != "Root":
            world[bone]=world[par]@local[bone]
    for s,wrist,sign in [("R",wr,1),("L",wl,-1)]:
        arm, hand, tool, elbow = [f"{n}_{s}" for n in ["Arm","Hand","Tool","Elbow"]]
        upper, lower = np.linalg.norm(local[hand][:3,3]), np.linalg.norm(local[tool][:3,3])
        # Wrist goals refer to the actual sword pivot; keep fixed lengths and bend elbows out/down.
        shoulder=world[arm][:3,3]
        direction=unit(wrist-shoulder)
        d=np.clip(np.linalg.norm(wrist-shoulder), abs(upper-lower)+.005, upper+lower-.003)
        pole=np.array([.8*sign,-.8,-.55])
        side=unit(pole-direction*np.dot(pole,direction))
        along=(upper**2-lower**2+d**2)/(2*d)
        elbow_at=shoulder+direction*along+side*math.sqrt(max(0,upper**2-along**2))
        wrist_at=shoulder+direction*d
        upper_dir=unit(elbow_at-shoulder)
        lower_dir=unit(wrist_at-elbow_at)
        bend=unit(np.cross(upper_dir, lower_dir))*sign
        upper_r=basis(upper_dir,bend)
        lower_r=basis(lower_dir,bend)
        parent=rest[arm][0]
        local[arm][:3,:3]=world[parent][:3,:3].T @ upper_r
        local[hand][:3,:3]=upper_r.T @ lower_r
        local[elbow][:3,:3]=upper_r.T @ basis(unit(upper_dir+lower_dir),bend)
        if s=="R":
            blade=unit(np.asarray(blade))
            ref=UP if abs(np.dot(blade,UP))<.94 else FRONT
            aim=basis(blade,np.cross(blade,ref))
            local[tool][:3,:3]=lower_r.T @ aim
    local["Head"][:3,:3]=rotation(-tx*.45,-ty*.7,-tz*.8)
    return local

def export(jar, check=False):
    rest=rig(jar)
    source=json.loads((BASE/"art/motion_poses.json").read_text())
    included=["Torso","Chest","Head","Arm_R","Hand_R","Elbow_R","Tool_R","Arm_L","Hand_L","Elbow_L","Tool_L"]
    TARGET.mkdir(parents=True,exist_ok=True)
    for name, poses in source.items():
        if name in {"coordinates", "columns"}:
            continue
        times=[round(p[0]/20,6) for p in poses]
        assert times[0]==0 and times==sorted(set(times)), name
        local=[make_pose(rest,p) for p in poses]
        tracks=[]
        for bone in included:
            matrices=[FIRST_TRACK_PRE@f[bone] if bone==included[0] else f[bone] for f in local]
            assert all(np.allclose(m[:3,:3].T@m[:3,:3],np.eye(3),atol=1e-6) and np.linalg.det(m[:3,:3])>.999 for m in matrices)
            tracks.append({"name":bone,"time":times,"transform":[[float(v) for v in m.flatten().round(6)] for m in matrices]})
        payload=json.dumps({"animation":tracks},indent=None,separators=(",",":"))+"\n"
        target=TARGET/(name+".json")
        if check:
            assert target.read_text()==payload,f"{target} needs regeneration"
        else:
            target.write_text(payload)
        print(name, len(poses), "poses", len(included), "tracks", times[-1], "seconds; root unkeyed")

if __name__=="__main__":
    cli=argparse.ArgumentParser()
    cli.add_argument("epic_fight_jar", type=Path)
    cli.add_argument("--check", action="store_true")
    args=cli.parse_args()
    export(args.epic_fight_jar,args.check)
