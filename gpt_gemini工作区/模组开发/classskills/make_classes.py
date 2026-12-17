"""Offline art source. Pillow is needed only to regenerate the committed atlas."""
from math import pi, sin, cos
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops

out = Path(__file__).parent / 'src/main/resources/assets/classskills/textures/vfx'
out.mkdir(parents=True, exist_ok=True)
atlas = Image.new('RGBA',(2048,2560),(255,255,255,0))
def pt(a,r):
    return (768+3*r*cos(a),768+3*r*sin(a))
def line(points,w=3,b=255):
    d.line(points,b,round(w*3),joint='curve')
def ring(r,w=2,b=255):
    d.ellipse((768-3*r,)*2+(768+3*r,)*2,outline=b,width=round(3*w))
def star(n,r,s,w=3):
    line([pt(i*pi/n,r if i%2==0 else s) for i in range(2*n+1)],w)
def motif(n,coords,w=3):
    for i in range(n):
        line([pt((2*i+x)*pi/n,y) for x,y in coords],w)
def runes(n,r):
    for i in range(n):
        a=2*pi*i/n
        p=lambda x,y:pt(a+x/r,r+y)
        line([p(-7,9),p(0,0),p(7,9 if i%2 else -8)],2.6)
        line([p(0,-10),p(0,9)],2.6)
        if i%3: line([p(-7,-6),p(6,-6)],2)
for k in range(20):
    m=Image.new('L',(1536,1536))
    d=ImageDraw.Draw(m)

    if k in (0,1,2,3,4,5,6,7,13,15,16):
        ring(252,4); ring(242,1.8)
    if k in (0,1):
        n=8 if k==0 else 6
        for r in (235,198,155,78):
            line([pt(i*2*pi/n,r) for i in range(n+1)],7)
        motif(n,[(-.72,168),(0,109),(.72,168),(0,143),(-.72,168)],5)
        runes(n*3,216)
        star(n,89,44,5)
    if k==2:
        ring(204,4)
        motif(16,[(0,232),(0,145)],6)
        motif(16,[(-.68,216),(-.83,163),(0,190),(.83,163),(.68,216),(0,203),(-.68,216)],4)
        motif(8,[(0,25),(.26,79),(-.18,98),(.39,145),(.26,198),(.8,242)],5)
        motif(8,[(-.18,98),(-.39,124),(-.84,138)],2)
    if k==3:
        motif(12,[(-1,128),(.84,238),(.15,151),(.96,174),(-.2,75),(-1,128)],6)
        ring(141,4); star(6,116,36,6); runes(18,119)
    if k==4:
        for side in (-1,1):
            for r in (84,140,192):
                motif(6,[(0,r),(side*.42,r+35),(side*.44,r+55)],4)
        motif(6,[(0,0),(0,244)],6); star(6,168,64); star(6,83,41,5)
    if k==5:
        runes(36,222); ring(203)
        for i in range(6):
            line([pt(i*pi/3+u*.036,204-u*1.85) for u in range(100)],5)
            line([pt(i*pi/3+u*.036,188-u*1.75) for u in range(100)],2)
    if k==6:
        runes(36,220); ring(201); star(12,202,106,4); star(6,184,82)
        motif(12,[(-.44,177),(0,235),(.44,177),(0,137),(-.44,177)],3)
        ring(86); star(8,80,27,4)
    if k==7:
        motif(8,[(-.86,114),(0,236),(.86,114),(0,158),(-.86,114)],4)
        motif(8,[(0,78),(0,222)],5)
        for r in (100,129,158):
            motif(8,[(-.36,r-27),(0,r),(.36,r-27)],3)
        motif(96,[(0,241),(0,229)])
    if k==13:
        motif(6,[(-1,149),(-.71,206),(0,134),(.46,234),(.76,129),(1,149)],5)
        star(6,208,51,4); ring(118,4)
    if k==15:
        ring(178,4); star(4,235,42,8)
        motif(4,[(-.61,135),(0,81),(.61,135)],7)
        ring(50,6)
    if k==16:
        for i in range(32):
            d.arc((15,15,1521,1521),i*11.25,i*11.25+6,0,32)
        motif(4,[(-.12,210),(0,175),(.12,210)],6)
    if k==17:
        for i in range(2):
            pts=[(75,205),(768,48),(1461,205),(1300,1070),(768,1480),(236,1070)]
            pts=[(768+(x-768)*(1-i*.18),768+(y-768)*(1-i*.18)) for x,y in pts]
            d.polygon(pts,76 if not i else 48)
            line(pts+pts[:1],12 if not i else 6)
        star(4,183,45,9)
    if k==18:
        for r in range(246,0,-1):
            d.ellipse((768-3*r,)*2+(768+3*r,)*2,round(255*min(1,(246-r)/50)))
    if k==19:
        for side in (-1,1):
            for j in range(5):
                pts=[(768+side*x,y) for x,y in [(42,840+j*95),(740-j*66,180+j*191),(600-j*60,545+j*129),(42,880+j*95)]]
                line(pts,7)
        star(4,96,28,7)
    if k==8: ring(250,6); ring(233,2)
    if k==9:
        d.polygon([pt(i*pi/4,242 if i%2==0 else 25) for i in range(8)],255)
        star(8,113,28,5)
    if k==10:
        for i,b in enumerate([120,245,175,85]):
            d.polygon([(768,768),pt(i*pi/2,246 if i%2 else 166),pt((i+1)*pi/2,166 if i%2 else 246)],b)
        star(2,166,246,10)
    if k==11:
        for y in range(1536):
            d.line((0,y,1535,y),round(255*(y/1536)**2))
    if k==12:
        for y in range(1536):
            d.line((0,y,1535,y),round(255*(1-abs(y/768-1))**3))
    if k==14:
        for r in range(250,0,-1):
            d.ellipse((768-3*r,)*2+(768+3*r,)*2,round(255*(1-r/250)**3))
    m=m.resize((512,512),Image.Resampling.LANCZOS)
    if k not in (11,12,14):
        glow=m.filter(ImageFilter.GaussianBlur(5)).point(lambda p:min(150,p*2))
        m=ImageChops.add(m,glow)
    tile=Image.new('RGBA',m.size,'white')
    tile.putalpha(m)
    atlas.paste(tile,(k%4*512,k//4*512))
atlas.save(out/'classes.png')

