"""Rebuild Magic Broom assets with Pillow. No downloaded artwork."""
from pathlib import Path
from PIL import Image, ImageDraw
from math import exp, hypot, sin
import json,random

assets=Path(__file__).resolve().parent/'src/main/resources/assets/magicbroom'
def path(name):
    f=assets/name
    f.parent.mkdir(exist_ok=True,parents=True)
    return f
def write(name,data):
    path(name).write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')

icon=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(icon)
def star(x,y,r,color):
    d.line((x-r,y,x+r,y),color)
    d.line((x,y-r,x,y+r),color)
    d.point((x,y),'white')
dark='#251631'
d.polygon([(1,27),(4,24),(3,24),(8,19),(12,18),(14,15),(17,18),(13,25),(8,30),(8,28),(3,31),(4,28)],dark)
d.polygon([(3,27),(9,20),(13,18),(15,20),(12,25),(6,29),(7,26)],'#c76432')
for x,y,c in [(4,26,'#ffdb80'),(5,28,'#fff3ac'),(8,27,'#f89e3c'),(10,26,'#ffdc66'),(6,24,'#e29436')]:
    d.line((x,y,14,19),c)
for c,w in [(dark,5),('#603465',3),('#af6d91',1)]:
    d.line([(13,19),(23,9),(26,5),(28,5)],c,w)
d.line((15,18,24,9),'#371b45')
for x,y in [(11,18),(14,15),(22,7),(25,4)]:
    d.line((x-1,y,x+3,y+4),dark,3)
    d.line((x-1,y,x+3,y+4),'#d98a39')
    d.line((x,y+1,x+1,y+2),'#fff2a1')
for x,y in [(28,4),(14,18)]:
    for r,c in [(3,dark),(2,'#4351d1'),(1,'#20eaff')]:
        d.polygon([(x-r,y),(x,y-r),(x+r,y),(x,y+r)],c)
    d.point((x,y-1),'white')
for x,y,r,c in [(5,15,2,'#66daff'),(21,23,2,'#aa84ff'),(14,6,1,'#ffd663'),(24,16,1,'#4ef9f7'),(2,20,1,'#a879ff')]:
    star(x,y,r,c)
icon.save(path('textures/item/magic_broom_icon.png'))

sheet=Image.new('RGB',(64,64))
rng=random.Random(42)
for y in range(64):
    for x in range(64):
        noise=rng.randint(-8,8)
        if y<28:
            t=(x+round(sin(y*.52+x*.23)))%6
            color=[(43,20,53),(81,38,79),(123,70,97),(83,43,82),(52,27,59),(64,30,71)][t]
            if y%9==2 and x%4 in (1,2):color=(193,109,72)
        elif y<40 and x<20:
            color=[(129,60,27),(232,154,52),(255,230,133),(255,194,71),(162,78,29)][(x+y)%5]
        elif y<40:
            color=[(85,34,192),(108,105,255),(44,211,255),(166,255,255),(42,146,224)][(x+y//2)%5]
        else:
            t=(x+(y//6 if x>29 else 0))%5
            color=[(174,76,28),(247,170,56),(255,225,129),(255,196,72),(205,116,39)][t]
            if x>=30:color=(color[0]-17,color[1]-35,color[2]+14)
        sheet.putpixel((x,y),tuple(max(0,min(255,k+noise)) for k in color))
sheet.save(path('textures/entity/magic_broom.png'))

spark=Image.new('RGBA',(64,64))
for j in range(64):
    for i in range(64):
        x,y=abs(i-31.5)/32,abs(j-31.5)/32
        r=hypot(x,y)
        brightness=min(1,(exp(-r*5)*.78+exp(-x*y*132)*(1-r)**2*1.8)*max(0,1-r))
        spark.putpixel((i,j),(int((110+145*brightness)*brightness),int(245*brightness),
                                  int(255*brightness),int(255*brightness)))
spark.save(path('textures/fx/broom_spark.png'))
write('models/item/magic_broom.json',{'parent':'minecraft:item/handheld','textures':{'layer0':'magicbroom:item/magic_broom_icon'}})
for lang,name,descend,charge,lines in [
 ('zh_cn','星辉魔法扫帚','扫帚下降','✦ 星辉汇聚 ✦',[
 '§b主手长按右键 0.5 秒召唤并骑乘','§d约 4 倍创造飞速 · 松开方向键悬停',
 '§7W / S 沿视线飞行 · A / D 横移','§7空格升 · 左 Ctrl 降（默认）· Shift 收回']),
 ('en_us','Starlight Magic Broom','Descend on broom','Gathering starlight',[
 '§bHold right-click for 0.5s in the main hand to ride.',
 '§d4x creative speed. Release movement keys to hover.',
 '§7W / S follow your gaze. A / D strafe.',
 '§7Space ascends. Left Ctrl descends by default. Shift recalls.'])]:
    write('lang/'+lang+'.json',{'item.magicbroom.magic_broom':name,'entity.magicbroom.magic_broom':name,
        'key.magicbroom.descend':descend,'magicbroom.summon':charge,
        **{'magicbroom.tip.'+str(i):text for i,text in enumerate(lines)}})
print('Magic Broom assets generated.')