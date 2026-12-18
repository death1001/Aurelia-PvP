"""Build the Aurelia pixel sprites with Pillow. Coordinates are native texels."""
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1]/'src/main/resources/assets/infinitygauntlet/textures'
gems = {
    'power': ('240e43 52158d 8820df bc58ff eca8ff', [(9,4),(21,4),(28,14),(22,25),(10,27),(3,16)]),
    'space': ('0c1b50 143799 1265ee 34bdff 99faff', [(11,3),(25,7),(27,20),(20,28),(6,24),(4,11)]),
    'reality': ('3b0929 8e0b3a e21244 ff5260 ffac9f', [(16,2),(27,15),(16,29),(4,16)]),
    'soul': ('491326 a12a15 f45a12 ff9d29 ffdf86', [(17,2),(24,12),(26,19),(22,26),(15,29),(7,25),(5,17)]),
    'time': ('062f39 046051 00a76b 36ef97 acffcf', [(12,3),(21,3),(26,9),(22,24),(17,28),(8,28),(5,21),(8,7)]),
    'mind': ('47200e 98520d e79a08 ffdb2b fffb92', [(4,11),(11,6),(21,6),(28,11),(16,27)]),
}
ink='#180f25'
white='#fffde6'
def canvas(size):
    global im,d
    im=Image.new('RGBA',(size,size))
    d=ImageDraw.Draw(im)
def colors(s):
    return ['#'+v for v in s.split()]
def jewel(x,y,c):
    d.polygon([(x,y-3),(x+3,y),(x,y+3),(x-3,y)],ink)
    d.rectangle((x-1,y-1,x+1,y+1),c[1])
    d.line((x-1,y+1,x+1,y-1),c[3])
    d.point((x-1,y-1),white)
    d.point((x,y),c[4])

for name,(palette,outline) in gems.items():
    canvas(32)
    c=colors(palette)
    inner=[((x+14)//2,(y+13)//2) for x,y in outline]
    d.polygon(outline,c[0],ink,3)
    rim=[(round(x*.82+2.8),round(y*.82+2.8)) for x,y in outline]
    for k,b in enumerate(rim):
        a=rim[k-1]
        p,q=inner[k-1],inner[k]
        bright=sum(a+b)<60
        d.polygon([a,b,p],c[4 if bright else 2])
        d.polygon([p,b,q],c[2 if bright else 1])
    d.polygon(inner,c[3])
    d.polygon([inner[0],inner[1],(13,17),inner[-1]],c[4])
    d.line(inner+[inner[0]],c[2])
    d.line((10,12,16,12),white)
    d.line((13,9,13,15),white)
    d.point((19,19),white)
    im.save(root/'item'/(name+'_stone.png'))

canvas(32)
gold=colors('482031 843c22 c57523 f6b83c ffe887 fff6cd')
def plate(x,y,w,h):
    r=x+w-1
    b=y+h-1
    d.rectangle((x,y,r,b),ink)
    d.rectangle((x+1,y+1,r-1,b-1),gold[1])
    d.rectangle((x+1,y+1,r-2,b-2),gold[3])
    d.line((x+1,b-2,r-2,b-2),gold[2])
    d.line((x+2,y+1,r-2,y+1),gold[4])
    d.point((x+1,y+1),gold[5])
    d.point((r-1,b-1),gold[0])

plate(8,14,18,16)
plate(6,24,22,7)
plate(7,21,20,5)
for x in (9,23):
    d.rectangle((x,26,x+1,28),gold[1])
    d.point((x,26),white)
for x,y in [(6,4),(12,1),(18,2),(24,5)]:
    plate(x,y,6,7)
    plate(x,y+5,6,7)
    plate(x,10,6,7)
    d.line((x+1,y+2,x+1,y+4),gold[4])
    d.point((x+4,y+4),gold[2])
    d.line((x+1,10,x+4,10),gold[2])
    d.line((x+1,11,x+4,11),gold[4])
    d.line((x+1,15,x+4,15),gold[3])
plate(2,11,6,9)
plate(4,16,7,6)
d.line((3,13,3,15),gold[4])
d.line((4,15,6,15),gold[2])
d.polygon([(6,14),(29,14),(26,21),(17,26),(9,22)],gold[2],ink)
d.line([(8,15),(11,20),(17,23),(24,19),(27,15)],gold[4],2)
d.line([(10,16),(17,20),(25,16)],gold[0],2)
for j,(palette,_) in enumerate(gems.values()):
    x,y=[(9,13),(15,12),(21,12),(27,13),(6,17),(17,19)][j]
    if j==5:
        d.polygon([(17,14),(22,19),(17,24),(12,19)],gold[4],gold[0])
    jewel(x,y,colors(palette))
d.line([(13,26),(17,28),(21,26)],gold[0],2)
d.point((17,27),white)
for x in (8,25):
    d.line((x,26,x,28),gold[4])
for x in (12,22):
    d.point((x,22),white)
d.line((10,24,14,24),gold[3])
d.line((20,24,24,24),gold[3])
im.save(root/'item/infinity_gauntlet.png')

canvas(64)
for y in range(64):
    for x in range(64):
        a,b=min(x,63-x),min(y,63-y)
        edge=min(a,b)
        alpha=18+max(0,14-edge)*6
        if (x+y)%16==0 or (x-y)%16==0:
            alpha+=24
        d.point((x,y),(228,19,74,alpha))
        if a+b in (10,14,20) or (edge==2 and max(a,b)<27):
            d.point((x,y),(255,76,94,205))
        if (a+b==15 or edge==0 or a==b==6):
            d.point((x,y),(255,194,148,230))
        if abs(a-7)+abs(b-7)<=2 or (31-a)+b in (6,7) or (31-b)+a in (6,7):
            d.point((x,y),(255,232,185,245))
        if abs(a-7)+abs(b-7)==4 or (31-a)+b==10 or (31-b)+a==10:
            d.point((x,y),(255,58,95,236))
im.save(root/'entity/reality_wall.png')
