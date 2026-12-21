#!/usr/bin/env python3
"""Deterministic two-bone IK export for the installed Epic Fight BIPED rig."""
import argparse
import json
import math
import zipfile
from pathlib import Path
import numpy as np

BASE = Path(__file__).resolve().parents[1]
TARGET = BASE / "src/main/resources/assets/guandao/animmodels/animations/biped/guandao"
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

# tick, spine pitch/yaw/roll, grip midpoint relative to shoulders,
# shaft azimuth/elevation in the chest frame, grip span, cutting edge roll
ready=[8,20,0,0,-.24,.32,18,18,.44,8]
wind=[16,-65,-9,.06,-.18,.28,-24,8,.51,0]
strike=[10,52,2,0,-.12,.42,34,0,.48,0]
through=[16,107,9,-.02,-.16,.34,30,6,.51,0]
drag=[14,-58,-5,.07,-.32,.25,-35,-54,.46,17]
high=[-9,47,4,-.01,.08,.33,23,49,.41,-92]
load=[-12,31,3,0,.28,.46,12,78,.29,90]
slam=[31,57,1,0,-.07,.39,29,-32,.46,90]
def key(t,v):return [t]+v
sweep=[key(0,ready),key(2,wind),key(3,[15,-48,-6,.04,-.2,.34,-12,3,.5,0]),key(5,strike),key(7,through)]
clips={
 'sweep':sweep+[key(9,[12,76,6,0,-.22,.31,22,14,.46,12]),key(13,ready)],
 'reversal':sweep+[key(9,[14,106,8,0,-.1,.31,28,22,.49,-110]),key(11,[12,94,6,0,-.09,.33,28,12,.5,-178]),key(13,strike[:-1]+[-180]),key(15,wind[:-1]+[-180]),key(18,wind[:-1]+[-65]),key(21,ready)],
 'drag':[key(0,ready),key(2,drag),key(6,[13,-60,-5,.07,-.30,.24,-33,-52,.46,17]),key(12,drag),key(14,drag)],
 'lift':[key(0,drag),key(1,[19,-8,-7,0,-.28,.29,20,-21,.48,-15]),key(2,[10,51,-3,0,-.19,.38,37,-8,.48,-70]),key(3,[0,57,0,0,-.02,.43,30,24,.44,-64]),key(5,high),key(6,high),key(10,ready)],
 'backcut':[key(0,high),key(1,[-6,83,9,0,.11,.34,35,37,.43,-174]),key(3,[17,49,-4,0,-.12,.42,38,11,.48,-214]),key(5,[24,-25,-9,.04,-.21,.31,-7,-9,.47,-200]),key(7,[15,-38,-7,.03,-.25,.27,-13,3,.45,-97]),key(11,ready)],
 'cleave':[key(0,ready),key(5,[21,-22,-6,.04,-.29,.28,-9,3,.48,75]),key(11,[1,6,3,0,-.03,.39,16,47,.43,93]),key(17,load),key(21,[-14,35,2,0,.29,.47,15,82,.29,90]),key(22,[-7,41,2,0,.23,.46,23,62,.32,90]),key(24,slam),key(26,[35,60,1,0,-.12,.32,28,-30,.47,90]),key(29,[30,57,1,0,-.11,.32,28,-30,.47,90]),key(32,[21,45,0,0,-.23,.3,21,-13,.46,94]),key(36,ready)]
}
def sample(keys,t):
 for a,b in zip(keys,keys[1:]):
  if a[0]<=t<=b[0]:
   k=(t-a[0])/(b[0]-a[0])
   k=k+.48*k*(1-k)*(2*k-1)
   return np.array(a[1:])*(1-k)+np.array(b[1:])*k
def make_pose(rest, pose):
    tick,tx,ty,tz,x,y,z,az,el,span,roll=pose
    chest=rotation(tx,ty,tz)
    axis=chest@rotation(0,az,-el)
    blade=-axis[:,0]
    # EF applies -90 deg X to held items. Local -Z points along the shaft.
    shaft=axis@rotation(0,90,0)@rotation(0,0,roll+90)
    mid=np.array([0,.05,0])+chest@np.array([x,.58+y,z])
    local={bone : mat.copy() for bone, (_, mat) in rest.items()}
    local["Torso"][:3,:3] = rotation(tx,ty,tz)
    world = {"Root": np.eye(4)}
    for bone,(par,m) in rest.items():
        if bone != "Root":
            world[bone]=world[par]@local[bone]
    # Project the rigid grip into the reach of both shoulders, preserving separation.
    for _ in range(16):
        for side,sign in [('R',1),('L',-1)]:
            dv=mid-sign*blade*span/2-world['Arm_'+side][:3,3]
            if np.linalg.norm(dv)>.56:mid-=dv-unit(dv)*.56
    wr,wl=mid-blade*span/2,mid+blade*span/2
    for s,wrist,sign in [("R",wr,1),("L",wl,-1)]:
        arm, hand, tool, elbow = [f"{n}_{s}" for n in ["Arm","Hand","Tool","Elbow"]]
        upper, lower = np.linalg.norm(local[hand][:3,3]), np.linalg.norm(local[tool][:3,3])
        # Wrist goals refer to the actual sword pivot; keep fixed lengths and bend elbows out/down.
        shoulder=world[arm][:3,3]
        direction=unit(wrist-shoulder)
        d=np.clip(np.linalg.norm(wrist-shoulder), abs(upper-lower)+.005, upper+lower-.003)
        assert abs(d-np.linalg.norm(wrist-shoulder))<1e-5,pose
        pole=chest@np.array([.85*sign,-.95,-.45])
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
        local[tool][:3,:3]=lower_r.T@shaft
    local["Head"][:3,:3]=rotation(-tx*.68,-np.clip(ty*.77,-66,66),-tz*.7)
    return local

def export(jar, check=False):
    rest=rig(jar)
    source={name:[[i/2,*sample(keys,i/2)] for i in range(2*keys[-1][0]+1)] for name,keys in clips.items()}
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
