"""Arcane Grapple procedural resource generator. Python 3 + Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw
from math import sin,cos,pi,exp,hypot
import random,json
random.seed(128)
root=Path(__file__).resolve().parent/'src/main/resources/assets/arcanegrapple'
def file(s):
    p=root/s
    p.parent.mkdir(exist_ok=True,parents=True)
    return p
def write(s,obj):
    file(s).write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
def clamp(x):return max(0,min(255,int(x)))
for kind in ('item/grapple_3d','entity/grapple_claw'):
    im=Image.new('RGB',(64,64))
    for y in range(64):
        for x in range(64):
            row=y//16
            a=y%16
            t=.46+.24*cos(x*.47)+.25*cos(a*.74)+random.uniform(-.09,.09)
            if a in (0,1,13,15) or x%16 in (0,15):t*=.32
            if row==0:color=(17+46*t,23+57*t,37+71*t)
            if row==1:color=(120+145*t,57+142*t,20+84*t)
            if row==2:
                r=hypot(x%16-7.5,a-7.5)
                f=exp(-abs(r-5)*1.3)+exp(-r*.67)
                color=(9+175*f,118+195*f,171+145*f)
            if row==3:color=(57+144*t,78+142*t,92+143*t)
            if row!=2 and x%16 in (2,13) and a in (2,13):color=(245,208,119)
            if kind.startswith('entity') and row==3 and a%5==1:color=(73,233,255)
            im.putpixel((x,y),tuple(map(clamp,color)))
    im.save(file('textures/'+kind+'.png'))
chain=Image.new('RGBA',(64,64))
for y in range(64):
    for x in range(64):
        u=abs(x-31.5)/32
        link=exp(-abs(hypot(u*2.5,(y-31.5)/29)-1)*10)
        k=clamp(246*exp(-u*4)+134*link+57*(1-u)*(1+sin(y*pi/32)))
        chain.putpixel((x,y),(k,k,k,k))
chain.save(file('textures/fx/grapple_chain.png'))
icon=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(icon)
black='#101322'
gold='#d8923c'
ice='#70ffff'
def rail(points,w,c):
    d.line(points,black,w+2)
    d.line(points,c,w)
rail([(7,29),(10,21),(8,19)],5,'#493343')
rail([(6,20),(17,10),(21,10)],8,'#435368')
rail([(3,18),(14,7),(20,6)],2,gold)
rail([(11,23),(23,11)],3,gold)
rail([(14,13),(24,3),(29,3)],2,'#b7cdda')
rail([(19,17),(28,10),(29,5)],2,'#839bb4')
rail([(17,14),(26,6)],2,ice)
d.line([(12,19),(21,10)],ice)
for r,c in [(7,black),(6,'#ffc96a'),(5,'#54404a'),(4,black),(3,'#17bcdc'),(2,'#72ffff'),(1,'#ffffff')]:
    d.ellipse((10-r,19-r,10+r,19+r),fill=c)
for i in range(6):
    a=i*pi/3
    d.point((round(10+5*cos(a)),round(19+5*sin(a))),'#ffeaa6')
d.line((25,4,31,4),ice)
d.line((28,1,28,7),ice)
d.point((28,4),'white')
icon.save(file('textures/item/grapple_icon.png'))

def gun(opened):
    parts=[]
    def box(x,y,z,w,h,l,mat=0,axis='x',angle=0):
        uv=[0,4*mat,4,4*mat+4]
        face={'texture':'#steel','uv':uv}
        if mat==2:face['forge_data']={'block_light':15,'sky_light':15}
        part={'from':[x-w/2,y-h/2,z-l/2],'to':[x+w/2,y+h/2,z+l/2],
              'faces':{k:face for k in ('up','down','east','west','north','south')}}
        if angle:part['rotation']={'origin':[x,y,z],'axis':axis,'angle':angle}
        parts.append(part)
    box(8,6,11,3,8,3,0,'x',-22.5)
    box(8,2.4,12.5,3.4,1,3.6,1)
    box(8,10,8,4.8,4.5,14)
    box(8,12.55,8,2.4,.65,13,1)
    box(8,13,11,1.4,.6,4,2)
    box(8,9.7,1.1,5.8,5.8,1.6,1)
    box(8,9.7,.1,4.9,4.9,1,0)
    box(8,9.7,-.51,3.3,3.3,.3,2)
    box(8,9.7,-.72,1.7,1.7,.25,0)
    for s in (-1,1):
        box(8+s*2.55,10.3,6,.5,1,8,2)
        box(8+s*2.52,11.45,6,.68,.65,9,1)
        for i,(d,r,m) in enumerate([(2.9,5.8,0),(3.5,4.9,1),(4,3.9,0),(4.4,3.1,2),(4.65,1.3,3)]):
            box(8+s*d,9.8,10,.64,r,r,m,'x',45 if i%2==0 else 0)
        for z in (3,5,7):box(8+s*2.49,8.9,z,.45,.85,.66,3,'x',22.5)
        if not opened:
            box(8+s*2.5,9,-1,.95,1.5,4,3)
            box(8+s*1.85,9,-4,.8,1,3,3,'y',22.5*s)
    if not opened:
        box(8,12,-1.4,1.45,1.2,4.2,3)
        box(8,11.3,-4,1,.85,2.8,3,'x',-22.5)
    else:box(8,13,4.5,1.3,.6,5,2)
    display={}
    for hand in ('lefthand','righthand'):
        display['firstperson_'+hand]={'rotation':[0,0,0],'translation':[0,1,-2],'scale':[.65]*3}
        display['thirdperson_'+hand]={'rotation':[90,0,0],'translation':[0,1,-1],'scale':[.76]*3}
    return {'textures':{'steel':'arcanegrapple:item/grapple_3d','particle':'#steel'},'elements':parts,'display':display}
for opened in (False,True):
    name='grapple_deployed' if opened else 'grapple'
    write('models/item/'+name+'_held.json',gun(opened))
    model={'loader':'forge:separate_transforms','textures':{'particle':'arcanegrapple:item/grapple_icon'},
        'base':{'parent':'arcanegrapple:item/'+name+'_held'},
        'perspectives':{k:{'parent':'minecraft:item/generated','textures':{'layer0':'arcanegrapple:item/grapple_icon'}}
                         for k in ('gui','ground','fixed')}}
    if not opened:model['overrides']=[{'predicate':{'arcanegrapple:deployed':1},'model':'arcanegrapple:item/grapple_deployed'}]
    write('models/item/'+name+'.json',model)
for lang,vals in {
 'zh_cn':['魔导机械勾爪','魔导锚头','§b右键发射或收回 · 射程 128 格','§6钉墙后主手左键牵引 · 中途收回保留惯性','§7松钩后免摔 4 秒 · Q 可丢出','[就绪 · 右键发射]','[卷线中]','[飞行 · %sm | 右键收回]','[已锁定 · %sm | 主手左键拉扯 / 右键收回]','[牵引 · %sm | 右键断绳]'],
 'en_us':['Arcane Grapple','Arcane Anchor','§bRight-click to fire or retract · 128 blocks','§6Left-click in main hand to reel in. Cut loose to glide.','§7Fall protection for 4s after release · Q to drop','[Ready | Use to fire]','[Rewinding]','[Extending · %sm | Use to recall]','[Latched · %sm | Attack to pull / Use to recall]','[Pulling · %sm | Use to detach]']}.items():
    keys=['item.arcanegrapple.grapple','entity.arcanegrapple.hook']+['arcanegrapple.'+k for k in ('tip.0','tip.1','tip.2','idle','cooldown','extending','latched','pulling')]
    write('lang/'+lang+'.json',dict(zip(keys,vals)))
print('Arcane Grapple assets generated.')
