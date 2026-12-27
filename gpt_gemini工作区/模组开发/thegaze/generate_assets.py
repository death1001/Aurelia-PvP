"""Generate all The Gaze resources. Python 3.9+, Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFilter
from math import sin,cos,atan2,hypot,exp,pi
import random,json
random.seed(4710)
root=Path(__file__).resolve().parent/'src/main/resources'
assets=root/'assets/thegaze'
fx=assets/'textures/fx'
items=assets/'textures/item'
for directory in (fx,items):directory.mkdir(parents=True,exist_ok=True)
def write(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
def layer(n=256):
    return Image.new('RGBA',(n,n))
def clamp(x):
    return min(255,max(0,int(x)))
def rgba(*values):return tuple(map(clamp,values))
eye,halo,lid,pupil=[layer() for i in range(4)]
for j in range(256):
    for i in range(256):
        x,y=(i-127.5)/128,(j-127.5)/128
        r=hypot(x,y)
        a=atan2(y,x)
        grain=random.uniform(-1,1)
        edge=(1-x*x)**.74*.74-abs(y)
        d=hypot(x*1.3,y)
        if edge>0:
            shade=min(1,edge*5)*(.94-.54*r)+grain*.055
            color=rgba(108+158*shade,15+237*shade,36+192*shade,edge*5200)
            if d<.575:
                fire=sin(94*a+7*d)+.7*sin(161*a-12*d)+.5*sin(307*a)+grain*.6
                glow=exp(-((d-.24)*9)**2)+.62*exp(-((d-.49)*45)**2)
                color=rgba((169+54*fire+135*glow)*min(1,(.59-d)*15),
                           4+glow*(47+28*fire),20+grain*12+glow*4,255)
                if abs(x)<.031*(1-(y/.39)**2):color=(6,1,8,255)
            eye.putpixel((i,j),color)
        blade=(1-abs(y)**1.55)-abs(x)*1.12
        if blade>0:
            pupil.putpixel((i,j),rgba(3+170*exp(-blade*14),0,8,blade*4200))
        boundary=.777+.21*x*x+.006*sin(56*x)+.003*grain
        h=boundary-y
        if h>=0:
            glint=exp(-h*70)
            lid.putpixel((i,j),rgba(2+glint*193,1+glint*23,5+glint*63,255*min(1,(1-abs(x))*15,(y+1)*6)))
        glow=exp(-r*r*4)*(1+.45*sin(a*17+r*8)+.21*grain)
        ring=sum(exp(-abs(r-k)*190) for k in (.465,.49,.714,.73))
        flare=exp(-abs(y+.02*sin(x*13))*24)*(1-abs(x))
        halo.putpixel((i,j),rgba(118*glow+175*ring+210*flare,9*glow+25*ring,212*glow+52*ring,255*min(1,(1-r)*5)))
veins=layer()
v=ImageDraw.Draw(veins)
for side in (-1,1):
    for k in range(45):
        x=128+side*random.randint(98,127)
        y=random.randint(75,181)
        for n in range(random.randint(6,16)):
            nx,ny=x-side*random.randint(2,6),y+random.randint(-5,5)
            if hypot((nx-128)*1.3,ny-128)<75:break
            v.line((x,y,nx,ny),(124,0,18,random.randint(44,155)))
            if random.random()<.26:v.line((nx,ny,nx-side*6,ny+random.randint(-8,8)),(146,4,22,76))
            x,y=nx,ny
alpha=eye.getchannel('A')
eye=Image.alpha_composite(eye,veins)
eye.putalpha(alpha)
draw=ImageDraw.Draw(eye)
for x,y,s in [(100,92,6),(112,86,2),(155,165,2)]:
    draw.ellipse((x-s,y-s,x+s,y+s),'#ffe3ca')
runes=layer()
draw=ImageDraw.Draw(runes)
def point(a,r):return (128+cos(a)*r,128+sin(a)*r)
for k in range(64):
    a=k*pi/32
    draw.line([point(a,68),point(a+.028,84),point(a+.058,72),point(a+.044,79)],'#ab1648')
    if k%4:continue
    path=[point(a,48)]
    for r in range(51,124,5):
        a+=random.uniform(-.095,.095)
        path.append(point(a,r))
        if random.random()<.37:draw.line([path[-1],point(a+.1,r+7),point(a+.13,r+11)],'#66207b')
    draw.line(path,'#ef2957')
halo=Image.alpha_composite(Image.alpha_composite(halo,runes.filter(ImageFilter.GaussianBlur(3))),runes)
for name,image in [('eye_iris',eye),('pupil',pupil),('halo',halo),('eyelid',lid)]:
    image.save(fx/f'gaze_{name}.png')

icon=layer(32)
d=ImageDraw.Draw(icon)
black='#100919'
gold='#ad6434'
light='#ffe291'
def line(points,c,w=1):d.line(points,c,width=w)
line([(2,29),(21,10)],black,4)
line([(2,29),(21,10)],'#542b68',2)
line([(3,29),(20,12)],'#271833')
for i in range(4,20,4):
    line([(i-2,30-i),(i+1,32-i)],gold,2)
    d.point((i-2,30-i),light)
for flip in (False,True):
    def claw(points,c,w):line([(31-y,31-x) if flip else (x,y) for x,y in points],c,w)
    for c,w in [(black,4),(gold,2),(light,1)]:
        claw([(15,16),(13,10),(14,6),(20,2)],c,w)
        claw([(16,14),(12,14),(9,10)],c,w)
        claw([(21,6),(24,2),(29,2)],c,w)
d.polygon([(14,10),(19,5),(26,5),(26,12),(21,17),(17,14)],black)
d.polygon([(15,10),(19,6),(25,6),(25,11),(21,16)],'#950331')
d.ellipse((17,7,24,14),'#ff2630')
d.polygon([(22,6),(22,11),(19,15),(19,10)],black)
line([(18,10),(20,8)],'#fff1a1')
d.point((23,12),'#ffb530')
icon.save(items/'gaze_staff_icon.png')

sheet=layer(64)
for y in range(64):
    for x in range(64):
        if x<32:
            b=(x+y//2)%8
            color=['#100b1b','#1f152d','#302041','#51375f','#261534','#170e23','#120919','#742047'][b]
        elif x<48:
            color=['#573025','#93502d','#c57c39','#efb859','#ffe3a0','#b16a38','#8a492e','#50222a'][(x+y//9)%8]
        else:color='#241127'
        sheet.putpixel((x,y),Image.new('RGB',(1,1),color).getpixel((0,0))+(255,))
for y in range(16):
    for x in range(16):
        r=hypot(x-7.5,y-7.5)
        c=rgba(255-(r-4)*45,12+120*exp(-abs(r-3)),26,255)
        if abs(x-7.5)<2*(1-((y-7.5)/7)**2):c=(9,0,16,255)
        sheet.putpixel((48+x,y),c)
ImageDraw.Draw(sheet).rectangle((51,3,52,4),'#ffefb4')
sheet.save(items/'gaze_staff_3d.png')

elements=[]
def box(x,y,z,w,h,depth,mat=0,angle=0):
    uv=[[0,0,2,16],[8,0,10,5],[12,0,16,4],[12,6,15,9]][mat]
    faces={}
    for side in ['up','down','north','south','west','east']:
        face={'uv':uv,'texture':'#staff'}
        if mat==2:face['forge_data']={'block_light':15,'sky_light':15}
        faces[side]=face
    part={'from':[x-w/2,y-h/2,z-depth/2],'to':[x+w/2,y+h/2,z+depth/2],'faces':faces}
    if angle:part['rotation']={'origin':[x,y,z],'axis':'z','angle':angle}
    elements.append(part)
box(8,5,8,1.65,38,1.65)
for y in [-14,-12,-5,4,11,17,19,21]:
    box(8,y,8,2.25,1,2.25,1)
for y in range(-10,18,3):
    box(8,y,8.88,1.94,.47,.23,1 if y%2 else 3,22.5)
    box(8,y,7.12,1.94,.47,.23,1 if y%2 else 3,-22.5)
box(8,23,8,4,2,3,1)
box(8,26,8,5,5,4,3,45)
box(8,26,8,4.55,4.55,4.3,2)
for s in [-1,1]:
    for x,y,w,h,a in [(2.8,22.8,1.4,5,-45),(4.5,26,1.4,5,-22.5),(4.6,29.5,.9,4,22.5),(2.5,29.4,.7,3,45),(3.7,21,.85,4,-45)]:
        box(8+s*x,y,8,w,h,2,1,s*a)
box(8,30.3,8,1.9,1.9,1.9,1,45)
models=assets/'models/item'
display={}
for hand in ('lefthand','righthand'):
    display['thirdperson_'+hand]={'rotation':[0,90,0],'translation':[0,2,1],'scale':[.91]*3}
    display['firstperson_'+hand]={'rotation':[0,-12,-19],'translation':[1,-2,-4],'scale':[.55]*3}
write(models/'gaze_staff_held.json',{'textures':{'staff':'thegaze:item/gaze_staff_3d','particle':'#staff'},
    'elements':elements,'display':display})
write(models/'gaze_staff.json',{'loader':'forge:separate_transforms',
    'textures':{'particle':'thegaze:item/gaze_staff_icon'},
    'base':{'parent':'thegaze:item/gaze_staff_held'},
    'perspectives':{k:{'parent':'minecraft:item/generated','textures':{'layer0':'thegaze:item/gaze_staff_icon'}}
                    for k in ['gui','ground','fixed']}})
write(root/'data/thegaze/capabilities/weapons/gaze_staff.json',{'type':'epicfight:spear','attributes':{
    'one_hand':{'impact':2.3,'max_strikes':1,'armor_negation':12.0},
    'two_hand':{'impact':1.6,'max_strikes':3,'armor_negation':0.0}}})
trail=layer(64)
for j in range(64):
    for i in range(64):
        t=j/63
        trail.putpixel((i,j),rgba(120+135*t,11+58*t**7,226-175*t,255*(i/63)**.55*sin(pi*t)**.45))
trail.save(fx/'trail.png')
write(assets/'item_skins/gaze_staff.json',{'trail':{'color':[255,230,255],'begin_pos':[0,.2,-.63],
    'end_pos':[0,.25,-1.58],'lifetime':6,'interpolations':5,
    'texture_path':'thegaze:textures/fx/trail.png','particle_type':'epicfight:swing_trail'}})
for lang,name,cd,tips in [
    ('zh_cn','凝视','凝视冷却: %ss',['§d主手长按右键 1.5 秒，松手取消','§5同维度天穹坠黑，爆发 2 秒后巨眼降罚',
    '§c其他玩家及附近 64 格敌对与中立生物受到 14 点魔法伤害','§7恐惧压迫 2 秒 · 直视巨眼 0.8 秒追加审判 · 冷却 120 秒']),
    ('en_us','The Gaze','Gaze cooldown: %ss',['§dHold right-click in the main hand for 1.5s. Release early to cancel.',
    '§5The sky darkens across the dimension. The eye strikes after 2s.',
    '§c14 magic damage to other players and hostile or neutral mobs within 64 blocks of the cast.',
    '§7Dread 2s · Look at the eye for 0.8s to be judged · Cooldown 120s'])]:
    write(assets/'lang'/f'{lang}.json',{'item.thegaze.gaze_staff':name,'thegaze.cooldown':cd,
        **{f'thegaze.tip.{i}':v for i,v in enumerate(tips)},
        **({'thegaze.verdict':'视线审判 · 降罚','thegaze.judgment':'避开巨眼',
            'thegaze.dread':'恐惧压迫 · 无法疾跑 / 移速降低'} if lang=='zh_cn' else
            {'thegaze.verdict':'Gaze Judgment · Condemned','thegaze.judgment':'Look away from the eye',
            'thegaze.dread':'Dread · Sprint blocked / movement slowed'})})
print('The Gaze assets generated.')
