"""Rebuild with Python 3, Pillow, NumPy and FFmpeg. Icon rows encode the left half only."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops
import math as m
import json

root = Path(__file__).parent / 'src/main/resources/assets/witherstorm'
def save(path, obj):
    p = root / path
    p.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(obj, Image.Image):
        obj.save(p)
    else:
        p.write_text(json.dumps(obj, ensure_ascii=False, indent=2)+'\n', encoding='utf8')

palette = ['100b1c','221731','39294e','66567d','a99ac1','670db5','a736ff','ef91ff','fff0ff']
def color(i):
    return bytes.fromhex(palette[int(i)]) + b'\xff'

icons = {
'morpher': ('变身器','Morpher',[
'.......0','..0...04','..30.043','..230326','.0120167','.0216505','..056767','03467888','..056767','.0216505','.0120167','..230326','..30.043','..0...04','.......0']),
'helmet': ('头盔','Helmet',[
'.0....04','.30.0433','.2303216','.0212157','.0433216','.0211332','.0200004','.0167603','.0211102','..030102','..020.01','..00...0']),
'chestplate': ('胸甲','Chestplate',[
'.0..04..','.30.030.','04330320','03212143','02614326','03132567','00121578','..032567','...04326','...01213','...02321','...01662','...00000']),
'leggings': ('护腿','Leggings',[
'..044443','..032167','..021213','..011110','..03220.','..02110.','..04530.','..03670.','..01560.','..03210.','..02110.','..00000.']),
'boots': ('靴子','Boots',[
'...0430.','..03210.','..02670.','..02110.','..04320.','.032110.','0466210.','0321110.','0000000.'])}
zh={'tooltip.witherstorm.bound':'§5变身专用 · 解除时消散','tooltip.witherstorm.morpher':'§d右键变身或解除 · 原护甲收入背包','message.witherstorm.full':'§c背包空间不足，请为原护甲腾出空位'}
en={'tooltip.witherstorm.bound':'Bound until transformation ends','tooltip.witherstorm.morpher':'Use to transform or revert. Armor moves to inventory.','message.witherstorm.full':'Make room for your equipped armor first.'}
for name,(cn,eng,rows) in icons.items():
    key='wither_storm_'+name
    zh['item.witherstorm.'+key]='凋零风暴'+cn
    en['item.witherstorm.'+key]='Wither Storm '+eng
    img=Image.new('RGBA',(16,16))
    for y,row in enumerate(rows,(16-len(rows))//2):
        for x,c in enumerate(row):
            if c!='.':
                for u in (x,15-x): img.putpixel((u,y),tuple(color(c)))
    save('textures/item/'+key+'.png',img)
    save('models/item/'+key+'.json',{'parent':'minecraft:item/generated','textures':{'layer0':'witherstorm:item/'+key}})

for lang,data in [('zh_cn',zh),('en_us',en)]: save('lang/'+lang+'.json',data)
for layer in (1,2):
    img=Image.new('RGBA',(64,32))
    def panel(x,y,w,h):
        for j in range(h):
            for i in range(w):
                v=min(i,w-i-1)
                c=3 if j==0 else (0 if (j-v//2)%4==3 else 1+int(v==0))
                img.putpixel((x+i,y+j),tuple(color(c)))
    def front(x,y,rows):
        for j,row in enumerate(rows):
            for i,c in enumerate(row+row[::-1]):
                if c!='.': img.putpixel((x+i,y+j),tuple(color(c)))
    for x,y,w,h,d in ([(0,0,8,8,8),(40,16,4,12,4)] if layer==1 else [])+[(16,16,8,12,4),(0,16,4,12,4)]:
        panel(x+d,y,w*2,d)
        for u,k in [(0,d),(d,w),(d+w,d),(2*d+w,w)]: panel(x+u,y+d,k,h)
    if layer==1:
        front(8,8,['3226','2117','4436','0003','0670','1102','02.1','01.0'])
        front(20,20,['43..','1343','2166','3257','0578','3257','2166','1343','0211','..32','..16','..03'])
        front(44,20,['43','34','26','17','06','30'])
        front(4,27,['43','26','17','32','00'])
        for x in range(16):
            for y in range(20,27): img.putpixel((x,y),(0,0,0,0))
    else:
        front(20,20,['4436','2117','1126','0023'])
        front(4,20,['32','21','10','32','43','26','17','06','32','21','10','00'])
    # Eight 2x2x2 cube nets for faceted trim. The model omits the vanilla hat.
    for i, tone in enumerate([0,1,2,3,5,6,7,8]):
        x,y=32+(i%4)*8,(i//4)*8
        for j in range(4):
            for k in range(8):
                shade = 1 if j==0 else -1 if k in (0,1,4,5) else 0
                img.putpixel((x+k,y+j),tuple(color(max(0,min(8,tone+shade)))))
    save(f'textures/models/armor/wither_storm_layer_{layer}.png',img)

atlas=Image.new('RGBA',(2048,2048))
for tile in range(4):
    mask=Image.new('L',(512,512))
    draw=ImageDraw.Draw(mask)
    def point(a,r): return (256+r*m.cos(a),256+r*m.sin(a))
    if tile<=1:
        for r in ([251,245,211,205,165] if not tile else [250,242,180,174,115]):
            draw.ellipse((256-r,256-r,256+r,256+r),outline=255,width=3)
        for i in range(48):
            a=i*m.tau/48
            draw.line([point(a+u*.024,r) for u,r in [(-1,218),(0,238),(1,218),(0,226),(-1,218)]],235,2)
            draw.line([point(a,208),point(a,193 if i%3 else 173)],255,2)
        for i in range(8):
            a=i*m.pi/4
            draw.line([point(a,202),point(a+m.pi*.75,202)],215,3)
            draw.line([point(a,145),point(a+.14,85),point(a,53),point(a-.14,85),point(a,145)],255,3)
    elif tile==2:
        draw.polygon([point(i*m.pi/16,240 if i%8==0 else 108 if i%2==0 else 26) for i in range(32)],255)
    else:
        for y in range(512):
            draw.line((0,y,511,y),int(180+75*m.sin(y*m.pi/511)))
        for x in range(512):
            y=256+90*m.sin(x*.047)+32*m.sin(x*.19)
            draw.line((x,y,x,y+10),255)
    if tile!=3:
        mask=ImageChops.add(mask,mask.filter(ImageFilter.GaussianBlur(5)),.8)
    sprite=Image.new('RGBA',mask.size,'white')
    sprite.putalpha(mask)
    atlas.paste(sprite,(tile*512,0))
save('textures/vfx/wither_storm.png',atlas)

# Complete the atlas before packaging and rebuild the storm HUD and audio.
import runpy
runpy.run_path(str(Path(__file__).with_name("make_storm.py")))
