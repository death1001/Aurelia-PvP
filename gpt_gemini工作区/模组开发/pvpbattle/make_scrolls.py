"""Generate Aurelia scroll sprites with Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw
assets=Path(__file__).resolve().parent/'src/main/resources/assets/pvpbattle'
out=assets/'textures/item'
out.mkdir(parents=True,exist_ok=True)
for name,colors in [('teleport','211740 452184 7342dc b48cff 67efff'),('revival','102d31 105344 079867 56e388 dfff86'),('binding','270f42 591880 a242df ed8fff ffeaff'),('demon','340919 771328 c82a36 ff603b ffd15b'),('swap','12253d 1b527a 2895b8 6de6ff ffe46b')]:
    im=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(im)
    ink,deep,mid,light,shine=['#'+c for c in colors.split()]
    def box(x,y,r,b,c): d.rectangle((x,y,r,b),c)
    def poly(points,c): d.polygon(points,c)
    for y in range(5,27):
        x=(26-y)//5+5
        box(x,y,x+18,y,'#391e2b')
        box(x+2,y,x+16,y,'#bf7343')
        box(x+3,y,x+15,y,'#f1be6d')
        box(x+4,y,x+13,y,'#ffdf94')
        box(x+4,y,x+5,y,'#fff3bf')
    for x,y in [(7,2),(3,23)]:
        box(x+2,y,x+20,y+6,'#391e2b')
        box(x,y+2,x+22,y+4,'#391e2b')
        box(x+1,y+1,x+21,y+5,'#391e2b')
        for j,c in enumerate(['#f6b94f','#fff3b1','#ffe391','#d98939','#955031']):
            box(x+3,y+j+1,x+18,y+j+1,c)
        for a in [x+4,x+15]:
            box(a,y+1,a+1,y+5,deep)
            box(a,y+2,a+1,y+3,light)
        box(x+19,y+1,x+20,y+5,'#a45235')
        box(x+18,y+2,x+21,y+4,'#ffcc69')
        box(x+19,y+3,x+20,y+4,'#743432')
    for x,y in [(11,13),(18,14)]:
        poly([(x,y),(x+4,y),(x+3,y+12),(x+1,y+10),(x-2,y+12)],deep)
    for r,c in [(8,ink),(7,deep),(6,mid),(5,deep)]:
        d.ellipse((16-r,15-r,16+r,15+r),fill=c)
    d.arc((10,9,22,21),185,310,light)
    if name=='teleport':
        poly([(11,18),(15,14),(16,15),(18,13),(16,11),(21,11),(21,16),(20,15),(16,19),(15,17),(13,19)],shine)
        box(18,12,20,13,'white')
    elif name=='binding':
        for x,y in [(12,14),(15,11)]:
            d.rounded_rectangle((x,y,x+5,y+5),2,outline=light,width=2)
        d.line((14,17,18,13),shine,2)
    elif name=='demon':
        poly([(11,11),(14,14),(18,14),(21,11),(20,16),(16,20),(12,16)],light)
        for x in [13,17]:
            box(x,15,x+1,16,ink)
            box(x,15,x+1,15,shine)
        box(16,18,16,19,deep)
    elif name=='swap':
        # Top arrow pointing right (gold shine)
        d.line((11,13,19,13),shine,2)
        poly([(18,10),(22,13),(18,16)],shine)
        # Bottom arrow pointing left (bright cyan)
        d.line((13,18,21,18),light,2)
        poly([(14,15),(10,18),(14,21)],light)
        box(19,12,20,13,'white')
        box(12,18,13,19,'white')
    else:
        poly([(16,16),(16,13),(18,11),(21,11),(20,15),(17,16),(16,20),(15,20),(15,17),(12,16),(11,13),(14,13)],light)
        d.line((15,17,20,12),shine)
        d.line((12,14,15,17),shine)
        box(15,16,16,19,shine)
    for x,y in [(5,11),(26,20)]:
        d.line((x-2,y,x+2,y),ink,3)
        d.line((x,y-2,x,y+2),ink,3)
        d.line((x-1,y,x+1,y),shine)
        d.line((x,y-1,x,y+1),shine)
        d.point((x,y),'white')
    im.save(out/(name+'_scroll.png'))
