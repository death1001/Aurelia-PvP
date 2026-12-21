"""Render posed armor proxy with the game mesh via Preview's depth buffer."""
from kinematics import *
from PIL import Image
from itertools import product
import struct
atlas=Image.open(BASE/'src/main/resources/assets/guandao/textures/item/jade.png')
parts=[]
def box(parent,lo,hi,col):
 parts.append((parent,np.array(list(product(*zip(lo,hi)))),col))
for b in mesh:
 x,y=b['faces']['south']['uv'][:2]
 c=atlas.getpixel((int(4*x),int(4*y)))
 a,b2=(np.array([b['from'],b['to']])-8)*1.09/16
 def tool(v):return [-v[2],v[0],-v[1]-.1925]
 box('Tool_R',tool(a),tool(b2),int.from_bytes(bytes(c),'big'))
box('Torso',[-.242,-.06,-.127],[.242,.62,.127],0x285065)
box('Torso',[-.26,.085,-.14],[.26,.15,.14],0xe6a743)
box('Torso',[-.18,.18,.126],[.18,.55,.149],0x147872)
box('Head',[-.217,0,-.217],[.217,.435,.217],0x617687)
box('Head',[-.21,.129,.217],[.21,.248,.229],0x0e2537)
box('Head',[-.235,.245,-.235],[.235,.304,.235],0xeab24e)
box('Head',[-.052,.198,.23],[.052,.35,.241],0x32dbb0)
for side,sign in [('R',1),('L',-1)]:
 box('Arm_'+side,[-.099,-.08,-.099],[.099,.3,.099],0x366883)
 box('Arm_'+side,[-.132,-.1,-.134],[.132,.075,.134],0x189278)
 box('Hand_'+side,[-.095,-.019,-.095],[.095,.219,.095],0x758895)
 box('Hand_'+side,[-.103,.15,-.1],[.103,.21,.1],0xd49234)
 box('Hand_'+side,[-.089,.22,-.089],[.089,.346,.089],0x293948)
 x=sign*.16
 box('Root',[x-.112,-.75,-.11],[x+.112,.034,.11],0x385467)
 box('Root',[x-.126,-.76,-.13],[x+.126,-.54,.175],0x193446)
 box('Root',[x-.128,-.48,-.135],[x+.128,-.35,.135],0x648590)
faces=np.array([[0,2,3,1],[4,5,7,6],[0,1,5,4],[2,6,7,3],[0,4,6,2],[1,3,7,5]])
with open(BASE/'build/poses.bin','wb') as file:
 for name,keys in clips.items():
  for tick in np.arange(0,keys[-1][0]+.01,.25):
   l=make_pose(rest,[tick,*sample(keys,tick)])
   w={'Root':np.eye(4)}
   for k,(pa,_) in rest.items():
    if pa:w[k]=w[pa]@l[k]
   file.write(struct.pack('>if',len(parts),1.08 if name in ['lift','drag','cleave'] else .53))
   for parent,points,col in parts:
    world=points@w[parent][:3,:3].T+w[parent][:3,3]
    file.write(struct.pack('>i',col)+world.astype('>f4').tobytes())
