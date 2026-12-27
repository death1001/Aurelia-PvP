"""Build the editable vanilla item model; no texture or binary export."""
from pathlib import Path
import json
root=Path(__file__).resolve().parents[3]/'gpt_gemini工作区/模组开发/eclipseking/src/main/resources/assets/eclipseking'
out=root/'models/item/authority.json'
faces='north south up down west east'.split()
pieces=[]
def box(x,y,z,w,h,d,material,tilt=0):
    element={'from':[x,y,z],'to':[round(x+w,3),round(y+h,3),round(z+d,3)],'faces':{f:{'texture':'#'+material,'uv':[2,2,13,13]} for f in faces}}
    if tilt: element['rotation']={'origin':[x+w/2,y+h/2,z+d/2],'axis':'z','angle':tilt}
    pieces.append(element)
for y,h,m in [(4,1,'gold'),(5,2,'dark'),(7,.6,'gold')]:
    for z in (1,14):box(1,y,z,14,h,1,m)
    for x in (1,14):box(x,y,2,1,h,12,m)
for z in (1,14):
    for x,h in [(1,4),(4.25,2.7),(7.25,6),(10.25,2.7),(13.5,4)]:
        box(x,7.6,z,1.5,h-1,1,'gold')
        box(x+.35,6,z-.15,.8,h+.5,1.3,'bronze')
        box(x+.35,6.6+h,z+.1,.8,1,.8,'gold')
for x in (1,14):
    for z in (4,7.25,10.5):
        box(x,7.6,z,1,3 if z==7.25 else 1.75,1.5,'gold')
for x in (2.8,5.2,10.1,12.6):box(x,5.55,.72,.75,.75,.35,'gold',45)
box(6.25,5.9,.4,3.5,3.5,.7,'gold',45)
box(6.8,6.45,.1,2.4,2.4,.4,'dark',45)
box(7.2,6.85,-.15,1.6,1.6,.35,'ruby',45)
box(7.8,7.42,-.24,.4,.4,.15,'light',45)
tex=dict(gold='gold_block',bronze='raw_gold_block',dark='polished_blackstone',ruby='redstone_block',light='shroomlight',particle='gold_block')
display={}
for key,rot,pos,scale in [('gui',[18,158,0],[0,0,0],.87),('fixed',[0,180,0],[0,0,0],.9),('head',[0,0,0],[0,7,0],1.08),('ground',[0,0,0],[0,3,0],.45),('firstperson_righthand',[0,-22,0],[1,2,0],.47),('thirdperson_righthand',[0,0,0],[0,3,1],.47)]:
    display[key]=dict(rotation=rot,translation=pos,scale=[scale]*3)
data=dict(textures={k:'minecraft:block/'+v for k,v in tex.items()},elements=pieces,display=display)
assert all(all(-16<=v<=32 for v in el['from']+el['to']) for el in pieces)
out.write_text(json.dumps(data,indent=1)+'\n',encoding='utf8')
print('crown elements',len(pieces))
