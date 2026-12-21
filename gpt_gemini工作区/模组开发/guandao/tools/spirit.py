"""Derive spirit and afterimage joints directly from the shipped EF motion assets."""
from kinematics import *
from pathlib import Path
import struct
dest=BASE/'src/main/resources/pvp/guandao/client'
dest.mkdir(exist_ok=True,parents=True)
with (dest/'joints.bin').open('wb') as f:
 for clip in ['cleave','drag','backcut']:
  tracks=json.loads((TARGET/(clip+'.json')).read_text())['animation']
  f.write(struct.pack('>i',len(tracks[0]['time'])))
  for i in range(len(tracks[0]['time'])):
   mats={b['name']:np.array(b['transform'][i]).reshape(4,4) for b in tracks}
   mats['Torso']=FIRST_TRACK_PRE.T@mats['Torso']
   w={'Root':np.eye(4)}
   for k,(pa,m) in rest.items():
    if pa:w[k]=w[pa]@mats.get(k,m)
   for bone in ['Torso','Head','Arm_R','Hand_R','Tool_R','Arm_L','Hand_L','Tool_L']:
    m=w[bone].copy();m[1,3]+=.76
    f.write(m[:3].T.astype('>f4').tobytes())
