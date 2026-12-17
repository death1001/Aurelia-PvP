"""Offline art source. Pillow is needed only to regenerate the committed atlas."""
from math import pi, sin, cos
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops

out = Path(__file__).parent / 'src/main/resources/assets/classskills/textures/vfx'
out.mkdir(parents=True, exist_ok=True)
atlas = Image.new('RGBA',(2048,2048),(255,255,255,0))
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
for k in range(16):
    m=Image.new('L',(1536,1536))
    d=ImageDraw.Draw(m)
    if k in (0,2,5):
        n=[12,8,6][(0,2,5).index(k)]
        ring(252,4); ring(242); ring(211,3); ring(204,1.5)
        runes(n*3,226)
        motif(n*12,[(0,201),(0,193)],2)
        motif(n,[(-.7,187),(0,251),(.7,187),(0,162),(-.7,187)],4)
        if k==0: star(12,204,128)
        if k==5: star(6,197,96,6)
    if k in (1,3,4):
        n={1:6,3:8,4:4}[k]
        ring(251,4); ring(238); ring(149); ring(91,4)
        star(n,248,100,5); star(n,220,83,2)
        motif(n,[(-1,165),(0,229),(1,165)],3)
        motif(n,[(0,124),(.14,175),(0,208),(-.14,175),(0,124)],3)
        if k==1:
            for a in [0,pi]:
                line([pt(a+i*2*pi/3,202) for i in range(4)],4)
            line([(580,635),(768,585),(956,635),(918,830),(768,969),(618,830),(580,635)],6)
        elif k==4:
            star(4,83,22,10); runes(16,201)
        else: star(8,80,39,4)
    if k in (6,7):
        n=16 if k==6 else 8
        motif(n,[(-1,142),(.35,249),(.06,182),(.86,210),(.55,157),(1,142)],6)
        ring(154,5); ring(143); ring(107,3); runes(24,125)
        star(8,106,48,6)
        motif(4,[(-.75,52),(.4,79),(0,14),(.9,50)],5)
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
    if k==13:
        d.rounded_rectangle((96,344,1440,1192),400,outline=255,width=120)
        line([(0,768),(450,768)],36); line([(362,768),(512,768)],18)
        line([(1086,768),(1535,768)],36)
    if k==14:
        for r in range(250,0,-1):
            d.ellipse((768-3*r,)*2+(768+3*r,)*2,round(255*(1-r/250)**3))
    if k==15:
        ring(251,5); ring(230,2); motif(12,[(-.5,230),(0,191),(.5,230)],6)
        motif(12,[(0,211),(0,248)],5)
    m=m.resize((512,512),Image.Resampling.LANCZOS)
    if k not in (11,12,14):
        glow=m.filter(ImageFilter.GaussianBlur(5)).point(lambda p:min(150,p*2))
        m=ImageChops.add(m,glow)
    tile=Image.new('RGBA',m.size,'white')
    tile.putalpha(m)
    atlas.paste(tile,(k%4*512,k//4*512))
atlas.save(out/'support.png')
