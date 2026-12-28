"""Malga's rest pose. Bedrock units, Y up, front -Z. Shared by BB, Blender and Forge."""
from pathlib import Path
import math,json,uuid,base64
import numpy as np
from PIL import Image
root=Path(__file__).resolve().parents[3]
project=root/'gpt_gemini工作区/模组开发/malga'
assets=project/'src/main/resources/assets/malga'
tex=assets/'textures/entity'
art=project/'art'
def dump(p,d):
    p.write_text(json.dumps(d,ensure_ascii=False,separators=(',',':')),encoding='utf8')
# UV family per material, four nonidentical forged swatches per family
names='void steel plate edge brass gold wine cloth coal ember flame heart bronze iron hot seam'.split()
colors=['18131e','302431','493541','614650','9b572f','e4a656','591728','932732','28191e','ce3712','ff6a0e','ffcf52','774129','41313a','86301d','5b2423']
rng=np.random.default_rng(294)
maps=[np.zeros((512,512,4),dtype=np.uint8) for _ in range(3)]
for i,h in enumerate(colors):
    for j in range(4):
        y,x=np.mgrid[:64,:64]
        v=np.minimum.reduce((x,y,63-x,63-y))
        pattern=rng.normal(0,4,x.shape)+rng.normal(0,5,(8,8)).repeat(8,0).repeat(8,1)+rng.normal(0,3,(32,32)).repeat(2,0).repeat(2,1)
        if i in (6,7): pattern+=np.sin(x*.45)*8+np.sin(y*3)*2
        if i in (9,10,11,14,15): pattern+=np.cos((x-32)/15)*16
        c=np.array(list(bytes.fromhex(h)))
        bevel=np.select([v<2,v<4,v<6],[-16,24,10],0)
        q=(pattern+bevel+9-y*.30)[:,:,None]
        u=(4*i+j)%8*64; w=(4*i+j)//8*64
        for k,p in enumerate(maps):
            rgb=c
            alpha=255
            if k:
                alpha=0
                if i in (9,10,11,14,15):
                    alpha=([230,255,255,115,38] if k==1 else [255]*5)[[9,10,11,14,15].index(i)]
                    if k==2: rgb=[[255,114,15],[255,191,47],[255,243,175],[248,78,9],[255,98,16]][[9,10,11,14,15].index(i)]
            p[w:w+64,u:u+64,:3]=np.clip(rgb+q,1,255)
            p[w:w+64,u:u+64,3]=alpha
for pix,fn in zip(maps,['malga','malga_glowmask','malga_phase2_glowmask']):
    Image.fromarray(pix).save(tex/(fn+'.png'))
bones={}; parts=[]
def bone(name,x,y,z,parent='root'):
    global active
    active=name
    bones[name]=dict(name=name,pivot=[x,y,z],cubes=[])
    if name!='root':bones[name]['parent']=parent
def box(m,x,y,z,a,b,c,r=0,rx=0,ry=0):
    i=names.index(m)*4+len(parts)%4
    u,v=i%8*64+2,i//8*64+2
    uv={s:dict(uv=[u,v],uv_size=[60,60]) for s in ['north','east','south','west','up','down']}
    p=[round(t,4) for t in (x,y,z)]
    size=[round(t,4) for t in (a,b,c)]
    o=[round(q-t/2,5) for q,t in zip(p,size)]
    rot=[round(t,4) for t in (rx,ry,r)]
    cube=dict(origin=o,size=size,uv=uv,pivot=p,rotation=rot)
    bones[active]['cubes'].append(cube)
    parts.append((active,m,cube))
def bar(m,x,y,X,Y,z,w,d):
    box(m,(x+X)/2,(y+Y)/2,z,w,math.hypot(X-x,Y-y)+.18,d,-math.degrees(math.atan2(X-x,Y-y)))
def gem(x,y,z,s):
    box('gold',x,y,z,s,s,.8,45)
    box('void',x,y,z-.5,s*.70,s*.70,.48,45)
    box('brass',x,y,z-.8,s*.37,s*.37,.25,45)
bone('root',0,0,0)
bone('pelvis',0,40,0)
box('steel',0,40,0,17,8,10)
box('bronze',0,42,0,19,4,11)
box('void',0,42,0,19.3,2.7,11.3)
gem(0,42,-6,4.7)
bone('spine_lower',0,43,0,'pelvis')
box('void',0,48,0,12,10,8)
for i in range(3):
    box('steel',0,45.5+i*2.8,0,13+i,2.4,9+i*.5)
    box('seam',0,46.8+i*2.8,0,12+i,.48,8.8+i*.5)
for s in (-1,1):
    bar('brass',s*2,44,s*4,53,-5.1,1,1)
    bar('ember',s*.6,44,s*1.4,53,-5.25,.42,.7)
bone('spine_upper',0,51,0,'spine_lower')
box('steel',0,54,0,17,6,11)
bone('chest',0,56,0,'spine_upper')
box('void',0,60,0,23,15,12)
box('steel',0,66,0,26,6,13)
for s in (-1,1):
    for i in range(3):
        x=s*(8.4+i*.9); y=54.6+i*4.1
        box('plate',x,y,-5.3,8+i*1.5,4.9,5.7,22*s)
        box('bronze' if i!=2 else 'gold',x,y+1.95,-5.55,8.2+i*1.5,.85,6,22*s)
        box('steel',x,y,5,8+i*1.5,5,5,-22*s)
        box('seam',x,y-1.95,5.3,8+i*1.5,.57,5,-22*s)
    bar('gold',0,67,12*s,70,-7.4,1.15,1.5)
    bar('brass',0,67,12*s,70,6.9,1.25,1.5)
    bar('plate',s*3,66,s*3,53,7.1,2.8,2)
    bar('ember',s*1.2,65,s*1.2,55,7.4,.5,1.3)
box('bronze',0,60,-7.6,10,10,3,45)
box('void',0,60,-8.2,9,9,3.1,45)
box('plate',0,60,7.2,5,5,2,45)
box('brass',0,60,8.3,3,3,.8,45)
bone('furnace_core',0,60,-9,'chest')
for x,h,m in [(-4,5,'ember'),(-2.5,8,'flame'),(0,10,'heart'),(2.5,8,'flame'),(4,5,'ember')]:
    box(m,x,60,-9.7,2 if x else 3,h,1.5)
for s in (-1,1):
    box('bronze',s*2,60,-10.7,1.05,10,1.2)
    for t in (-1,1):
        bar('gold',s*1.4,60+t*5,s*5.5,60+t*2.9,-10.4,.85,1.15)
        bar('steel',s*5.5,60+t*1,s*3.7,60+t*.3,-10.6,.95,1.4)
gem(0,66.4,-9.6,2.3)
bone('head',0,69,-1,'chest')
box('void',0,74,-1,10,11,10)
box('plate',0,78,-1,11,4,11)
box('steel',0,74.8,-6.3,9,7,2)
box('void',0,75.4,-7.2,10,3,1)
for s in (-1,1):
    box('flame',s*2.55,75.55,-7.82,3,.94,.5,s*18)
    box('heart',s*2.35,75.52,-8.12,1.2,.48,.25,s*18)
    bar('steel',s*4.65,75,s*3.5,69,-6.8,2.05,3)
    bar('plate',s*.95,74.3,s*2,69,-7.8,1.8,1.8)
    bar('brass',s*.7,76.4,s*5.6,78.4,-7.55,.75,1.5)
    bar('plate',s*.6,77.6,s*5.5,79.6,-6.8,1.72,2.4)
box('gold',0,78,-8.1,1.35,6,1.35)
box('bronze',0,75,-8.4,1.2,1.4,1.05,45)
for s,l in [(-1,'R'),(1,'L')]:
    bone('horn_'+l,s*5,77,0,'head')
    for x,y,X,Y,z,w in [(4.5,77,10,78,0,4.4),(9,78,14,80,.6,3.8),(13.6,79,14.5,84,1.1,3.1),(14.7,83,11.4,87,1.65,2.0)]:
        bar('steel',s*x,y,s*X,Y,z,w,w+1)
        bar('plate',s*x,y+.35,s*X,Y+.35,z-w/2-.55,w*.63,.45)
        bar('ember' if y<79 else 'hot',s*x,y-w*.32,s*X,Y-w*.32,z-w/2-.6,.55,.47)
    box('bronze',s*7.4,77.65,0,1.3,5.2,6.1,s*12)
    box('iron',s*11.3,79,.65,1.1,4.6,5.6,s*20)
    box('plate',s*11.5,86.5,1.7,1.8,2.4,2.85,45*s)
    bone('pauldron_'+l,15*s,65,0,'chest')
    for i in range(3):
        x=s*(15.6+2.9*i); y=67-i*2.8
        box('plate' if i==0 else 'steel',x,y,0,10-i,4.9,15-i,-s*26)
        box('gold' if i==0 else 'bronze',x,y-1.75,-.16,10.35-i,.9,15.5-i,-s*26)
    gem(s*16,66,-8.3,4.1)
    box('brass',s*15.7,66,7.7,3,3,.85,45)
    bone('upper_arm_'+l,19*s,63,0,'chest')
    bar('void',19*s,63,30*s,58,0,6.4,6.4)
    bar('plate',21*s,62,28*s,58.6,0,7.1,7.2)
    for x,y,m in [(23,61.2,'seam'),(26.7,59.6,'ember'),(29,58.6,'bronze')]:
        box(m,s*x,y,0,1,7.4,7.55,-s*24)
    bone('upper_forearm_'+l,30*s,58,0,'upper_arm_'+l)
    box('iron',30*s,59,.3,6.3,6.3,6.3,32*s)
    bar('steel',30*s,59,35*s,72,1.7,5.4,6.1)
    bar('plate',31*s,61,34*s,69,1,6.4,6.9)
    for x,y,m in [(31,61,'bronze'),(32,64,'hot'),(34,69,'gold'),(34.6,70.4,'steel')]:
        box(m,x*s,y,1,7,1.3,7.3,-s*21)
    bone('upper_hand_'+l,35*s,72,2,'upper_forearm_'+l)
    box('steel',s*35,74.8,5.5,7,6,2)
    for i in range(4):
        x=s*(32.5+i*1.65)
        box('plate',x,77.5,3.05,1.55,2.15,5.9)
        box('iron',x,75.4,.48,1.56,3.3,1.85)
        box('steel',x,73.85,1.1,1.54,1.45,2.25)
    box('steel',31.35*s,73.5,3,2.2,2.7,5,-s*22)
    bone('lower_arm_'+l,11*s,55,-.5,'chest')
    bar('void',11*s,55,21*s,45,-1.2,5.4,5.7)
    bar('plate',13*s,53,19*s,47,-1.55,6.1,6.35)
    for x,y,m in [(13,53,'bronze'),(17,49,'ember'),(20,46,'steel')]:
        box(m,x*s,y,-1.4,6.4,1.25,6.6,s*45)
    bone('lower_forearm_'+l,21*s,45,-2,'lower_arm_'+l)
    bar('iron',21*s,45,25*s,34,-2.5,4.85,5.1)
    bar('plate',21.6*s,43,24.7*s,35,-3,5.5,6.1)
    for x,y,m in [(21.6,43,'gold'),(22.1,41.5,'bronze'),(24,36.5,'seam'),(24.8,34.3,'brass')]:
        box(m,x*s,y,-3,6.3,1.25,6.5,s*20)
    bone('lower_hand_'+l,25*s,34,-3,'lower_forearm_'+l)
    box('steel',25*s,31.3,-3,5.5,5.2,5.3,13*s)
    for i in range(3):
        box('iron',s*(23.3+1.75*i),29.9,-5.25,1.56,3.8,2.45,8*s)
    box('plate',s*22.7,31,-4.3,2,3.6,3,-s*18)
    bone('chain_'+l,25*s,29,-4,'lower_hand_'+l)
    for j,(x,count) in enumerate([(23.5,4),(27.2,6)]):
        for i in range(count):
            odd=(i+j)%2; y=27-i*3.65
            m=['iron','hot','iron','ember','hot','flame'][i]
            for sign in [-1,1]:
                box(m,x*s+sign*(0 if odd else 1.37),y,-4+sign*(1.37 if odd else 0),.89,4.8,.89)
                box('ember' if i>=2 else 'hot',x*s,y+sign*2.32,-4,.89 if odd else 3.62,.89,3.62 if odd else .89)

    bone('thigh_'+l,6*s,39,0,'pelvis')
    bar('void',6*s,39,10*s,22,0,6.7,7.5)
    bar('plate',7*s,37,9.6*s,25,0,7.5,8.6)
    bar('hot',8*s,35,10.5*s,24,-4.3,.72,.65)
    for i in range(3):
        box('steel',s*(9+i),38-i*3.3,0,6,4,11,s*26)
        box('bronze',s*(9.7+i),36.6-i*3.3,-.1,6.2,.6,11.2,s*26)
    bone('shin_'+l,s*10,22,0,'thigh_'+l)
    bar('void',10*s,22,11*s,4,0,5.8,7)
    box('steel',10*s,21,0,7.4,7.4,8.5,45)
    gem(s*10,21,-4.8,6.6)
    box('plate',s*10.65,13,0,6.75,12,7.65,4*s)
    bar('steel',10*s,17,11*s,6,-3.9,4,1.55)
    bar('ember',10*s,16,11*s,7,-4.8,.65,.55)
    for y,m in [(16.9,'bronze'),(8,'brass'),(6.5,'steel')]:
        box(m,s*(11-(y-6)*.065),y,0,7.3,1.15,8.2,4*s)
    bone('foot_'+l,11*s,5,0,'shin_'+l)
    box('void',11*s,1.3,-1.8,7.8,2.6,11)
    box('steel',11*s,3.65,-1.4,7.45,3.5,9.6)
    for i in range(3):
        x=11*s+(i-1)*2.65
        box('plate',x,2,-6.8,2.45,3.9,4.6)
        box('brass',x,1.4,-9.45,2.25,2.8,1.7)
        box('gold',x,1,-10.5,2,2,1)
    box('brass',s*14.9,1.45,1.8,1.9,2.9,3.5)
bone('tabard',0,40,-6,'pelvis')
for s in [-1,1]:
    for i in range(3):
        h=16-i*2+(s if i==2 else 0)
        box('wine' if i!=1 else 'cloth',s*(3+i*2.1),40-h/2,-6.3+i*.42,3,h,1,10*s)
        box('wine' if i!=1 else 'cloth',s*(1.6+i*2.7),39-h/2,6.35-i*.38,3.6,h+3,1,8*s)
    box('bronze',s*2.65,33,-7.32,.52,14,.42)
box('cloth',0,32,-6.7,5.55,17,1)
box('wine',0,23.6,-6.7,3.75,3.75,.95,45)
box('brass',0,34.5,-7.35,.62,9,.4)
gem(0,28,-7.6,3.6)
bone('hammer',0,75,3)
box('iron',2,75,3,102,3,3)
box('steel',0,75,3,62,2.25,3.35)
for s in (-1,1):
    for x,m,w,h in [(30,'bronze',1,4),(39.6,'gold',1.4,4.6),(41,'iron',1.55,4.8),(43,'bronze',1,5)]:
        box(m,x*s,75,3,w,h,h)
box('brass',-46,75,3,4.8,6.2,6.2)
box('steel',-46.6,75,3,3.3,4.1,6.5)
box('gold',-49,75,3,1.2,5.2,5.2)
bone('hammer_head',50,75,3,'hammer')
box('void',50,75,3,10.5,19,11)
for s in (-1,1):
    box('plate',50,75+s*8.8,3,14,5.6,14)
    box('iron',50,75+s*11.5,3,12.7,1.45,12.7)
    box('ember',50,75+s*5.65,3,11.85,1,12.6)
    box('hot',50,75+s*6,3,12.15,.6,12.85)
    box('steel',50+s*4.8,75,3,2.75,10,13.5)
    box('brass',50+s*6,75,3,1.6,5,7.2)
    for z in [-4.2,10.2]:
        box('iron',50+s*4.85,75+s*8.95,z,3,5.35,.8)
        box('brass',50,75+s*4.6,z,1.15,6.6,.97)
gem(50,75,-4.95,6)
box('brass',50,75,10.65,5.9,5.9,.8,45)
box('steel',50,75,11.15,4.35,4.35,.55,45)
for s,l in [(-1,'R'),(1,'L')]: bone('grip_'+l,s*35,75,3,'hammer')
desc=dict(identifier='geometry.malga',texture_width=512,texture_height=512,visible_bounds_width=9,visible_bounds_height=7,visible_bounds_offset=[0,2.75,0])
dump(assets/'geo/malga.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=list(bones.values()))]})
dump(assets/'animations/malga.animation.json',dict(format_version='1.8.0',animations={'animation.malga.rest':dict(loop=True,animation_length=1,bones={'root':dict(rotation=[0,0,0])})}))
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'malga/'+str(s)))
def flip(p):return [-p[0],p[1],p[2]]
groups={}; tree=[]; elements=[]
for b in bones.values():
    name=b['name']
    group=dict(name=name,origin=flip(b['pivot']),uuid=uid(name),rotation=[0,0,0],children=[],export=True,isOpen=False)
    groups[name]=group
    (groups[b['parent']]['children'] if 'parent' in b else tree).append(group)
for i,(bn,m,c) in enumerate(parts):
    a=flip(c['origin']); b=flip([p+v for p,v in zip(c['origin'],c['size'])])
    a[0],b[0]=b[0],a[0]
    faces={k:dict(uv=[*f['uv'],f['uv'][0]+60,f['uv'][1]+60],texture=0) for k,f in c['uv'].items()}
    rx,ry,rz=c['rotation']
    elements.append({'name':f'{bn}_{m}_{i}','type':'cube','from':a,'to':b,'origin':flip(c['pivot']),'rotation':[rx,-ry,-rz],'box_uv':False,'faces':faces,'uuid':uid(i),'export':True})
    groups[bn]['children'].append(uid(i))
data='data:image/png;base64,'+base64.b64encode((tex/'malga.png').read_bytes()).decode()
dump(art/'Malga.bbmodel',dict(meta=dict(format_version='4.10',model_format='bedrock',box_uv=False),name='Malga',model_identifier='malga',resolution=dict(width=512,height=512),elements=elements,outliner=tree,textures=[dict(name='malga.png',id='0',uuid=uid('tex'),source=data,mode='bitmap',saved=False,width=512,height=512,uv_width=512,uv_height=512)]))
print(len(parts),'parts',len(bones),'groups')

