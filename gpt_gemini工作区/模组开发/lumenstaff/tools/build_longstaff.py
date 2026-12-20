"""Build the in-hand submodels and a static inventory silhouette. Units: 1/16 block."""
import json
from pathlib import Path
from math import sin,cos,pi
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/lumenstaff/models'
(root/'rig').mkdir(exist_ok=True)
parts={}
def box(name,x,y,z,w,h,d,c,rot=0,axis='z'):
    uv=[c%4*4,c//4*4,c%4*4+4,c//4*4+4]
    origin=[8+x,8+y,8+z]
    part={'from':[round(a-b/2,4) for a,b in zip(origin,(w,h,d))],'to':[round(a+b/2,4) for a,b in zip(origin,(w,h,d))],
          'faces':{s:{'texture':'#atlas','uv':uv} for s in 'north south east west up down'.split()}}
    if rot: part['rotation']=dict(origin=origin,axis=axis,angle=rot)
    if c in (2,3,7):part['shade']=False
    parts.setdefault(name,[]).append(part)
def post(y,w,h,c):box('rod',0,y,0,w,h,w,c)
post(-1,.89,21,0)
post(.3,1.08,5.8,6)
for i in range(9):post(-2.5+i*.69,1.15,.11,1 if i%4==0 else 5)
for y in [-11,-9.8,-4,4,8,9.7,10.4,11]:post(y,1.42 if y<8 else 1.8,.38,1)
post(-10.5,1.17,1.5,4)
box('rod',0,-11.8,0,1.15,1.15,.95,3,45)
post(10,1.36,2.9,5)
for s in (-1,1):
    for y in (-6.9,6.1):box('vein',0,y,s*.455,.23,5.1,.06,2)
    for y in (-9.1,-4.6,4.3,7.7,9.2):box('rod',0,y,s*.58,.51,.51,.21,7,45)
    box('rod',s*.91,10,0,.37,2.8,.54,4,-22.5*s)
    box('rod',s*1.37,11.2,0,.61,.61,.6,7,45)
# Hinged blades around the optical axis
for x,y,w,h,c,a in [(1.85,12.3,.72,3.2,1,-45),(2.93,14.22,.61,2.3,4,-22.5),(3.03,16.02,.48,1.76,1,22.5),(2.61,17,.39,1.12,7,22.5),(3.71,14.05,.33,2.4,1,-45),(4.57,14.95,.47,.47,2,45)]:
    box('fin',x,y,0,w,h,.64,c,a)
for s in (-1,1):box('fin',2.93,14.22,s*.34,.26,1.7,.09,2,-22.5)
for a in [0,45]:box('heart',0,14.6,0,1.78,3.35,1.78,2,a,'y')
for s in (-1,1):
    box('heart',0,14.6,s*1.14,1.13,1.13,.25,3,45)
    box('heart',0,14.6+s*1.63,0,1.24,1.24,1.24,3,45)
box('heart',0,17.04,0,.53,.53,.53,7,45)
for i in range(16):
    a=pi*i/8
    box('halo',round(2.28*cos(a),4),14.45,round(2.28*sin(a),4),.44 if i%4==0 else .25,.52 if i%4==0 else .19,.44 if i%4==0 else .25,3 if i%4==0 else 7,45)
def save(path,els,**kw):
    data=dict(textures={'atlas':'lumenstaff:item/piercer_atlas','particle':'#atlas'},ambientocclusion=False,gui_light='front',elements=els,**kw)
    (root/(path+'.json')).write_text(json.dumps(data,separators=(',',':'))+'\n')
for k,v in parts.items():save('rig/'+k,v)
import copy
mirror=copy.deepcopy(parts['fin'])
for e in mirror:
    e['from'][0],e['to'][0]=16-e['to'][0],16-e['from'][0]
    r=e['rotation']; r['origin'][0]=16-r['origin'][0];r['angle']*=-1
display={}
for key,angle,scale in [('gui',-42,.625),('ground',-45,.36),('fixed',-12,.49),('thirdperson_righthand',-12,1),('thirdperson_lefthand',12,1),('firstperson_righthand',-16,.54),('firstperson_lefthand',16,.54)]:
    display[key]=dict(rotation=[8,14,angle],translation=[-1,-1,0] if key=='gui' else [0,0,0],scale=[scale]*3)
save('item/piercer',sum(parts.values(),[])+mirror,display=display)
print({k:len(v) for k,v in parts.items()})
