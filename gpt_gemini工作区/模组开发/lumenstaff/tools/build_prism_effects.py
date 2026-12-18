from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
import argparse,math
p=argparse.ArgumentParser()
p.add_argument('output',type=Path)
args=p.parse_args()
P=args.output/'assets/lumenstaff/textures/effect'; P.mkdir(parents=True,exist_ok=True)
def put(im,name):
    im.save(P/(name+'.png'),optimize=True)
def mix(a,b,s):
    return tuple(round(x+(y-x)*s) for x,y in zip(a,b))
def haze(a,r):
    return a.filter(ImageFilter.GaussianBlur(r))
tau=math.tau
# Beam repeat tile: its endpoints match; warm polarized strands spiral down a white cyan core.
W,H=128,64
im=Image.new('RGBA',(W,H))
for y in range(H):
    v=(y-(H-1)/2)/((H-1)/2)
    for x in range(W):
        u=x/(W-1); wa=math.sin(tau*u*2); w2=math.cos(tau*u*4)
        halo=math.exp(-v*v*8.4)*.45
        edge=math.exp(-((v-(.49*wa))/.095)**2)*.44
        kernel=math.exp(-v*v*95)*(.84+.16*w2)
        amber=math.exp(-((v+.58*wa)/.05)**2)*.32
        s=(halo+edge+kernel+amber)*max(0,1-abs(v)**3)
        C=mix(mix((51,176,243),(243,255,255),min(1,kernel+edge*.32)),(255,203,115),amber*.88)
        im.putpixel((x,y),(*C,round(min(s,1)*255)))
put(im,'beam')
# Orb: gold shell, white-hot center with centered lens flares; transparent outside the halo.
N=128
im=Image.new('RGBA',(N,N))
for y in range(N):
    for x in range(N):
        X=((x+.5)*2-N)/N;Y=((y+.5)*2-N)/N
        rad=math.hypot(X,Y); t=math.atan2(Y,X)
        ring=math.exp(-((rad-.49)/.037)**2)
        ray=max(0,(math.cos(4*t)-.76)/.24)**2*max(0,1-rad)**1.3
        h=max(0,1-rad)**2
        core=math.exp(-(rad/.22)**2)
        s=min(1, .47*h + .70*ring + .93*core + .52*ray)
        c=mix((255,157,55),(255,255,241),min(1,core+ring*.33+ray*.5))
        im.putpixel((x,y),(*c,round(s*255)))
put(im,'orb')
# Ground seal: double ring, rune-like branching marks and corner diamonds.
N=512; mid=N/2
front=Image.new('RGBA',(N,N)); d=ImageDraw.Draw(front)
def spot(r,t): return (mid+r*math.cos(t),mid+r*math.sin(t))
def shell(r,w,col):
    d.ellipse((mid-r,mid-r,mid+r,mid+r),outline=col,width=w)
def path(points,col,w=4):
    d.line(points,fill=col,width=w,joint='curve')
blue=(102,209,255,236); core=(221,253,255,248); gold=(255,219,156,239); violet=(141,136,250,210)
shell(219,5,blue);shell(202,3,gold);shell(170,6,blue);shell(158,2,core);shell(71,3,violet)
for off in (0,math.pi/6):
    pts=[spot(153,off+tau*i/6) for i in range(6)]
    path(pts+[pts[0]],(126,172,255,184),3)
    pts=[spot(137,off+tau*i/3) for i in range(3)]
    path(pts+[pts[0]],(160,214,255,191),4)
for i in range(24):
    t=i*tau/24
    if i%3==0:
        pts=[spot(200,t),spot(185,t-.034),spot(172,t),spot(185,t+.034),spot(200,t)]
        path(pts,core,4)
        d.ellipse((*[v-2 for v in spot(186,t)],*[v+2 for v in spot(186,t)]),fill=gold)
    else:
        path([spot(177,t-.028),spot(190,t),spot(181,t+.026),spot(196,t+.038)],gold if i%2 else blue,3)
    path([spot(209,t),spot(215,t)],violet,2)
for i in range(8):
    t=i*tau/8
    path([spot(39,t),spot(59,t-.055),spot(65,t),spot(59,t+.055),spot(39,t)],blue,3)
polys=[spot(37,tau*k/8) for k in range(8)]
path(polys+[polys[0]],gold,3)
im=Image.alpha_composite(haze(front,8),front).resize((256,256),Image.Resampling.LANCZOS)
put(im,'rune')
# Wing: attach edge at U=0, pointed span along +U. Hand-polygon silhouette plus opalescent ribs.
N=256
fg=Image.new('RGBA',(N,N)); d=ImageDraw.Draw(fg)
sil=[(8,171),(27,124),(66,104),(105,55),(148,30),(226,18),(211,49),(236,49),(207,78),(242,82),(214,111),(197,117),(230,127),(194,149),(157,149),(180,177),(144,185),(104,166),(107,199),(90,211),(71,184),(48,174),(28,185)]
d.polygon(sil,fill=(51,167,215,96),outline=(123,221,246,251),width=3)
for pts in [
 [(17,163),(71,143),(114,76),(176,41),(225,19)],
 [(26,163),(82,147),(126,92),(175,63),(235,49)],
 [(30,166),(92,156),(164,100),(240,82)],
 [(32,168),(102,163),(164,137),(228,127)],
 [(34,169),(115,169),(147,176),(180,177)],
 [(34,171),(79,169),(90,211)],
]:
    d.line(pts,fill=(172,251,245,245),width=4,joint='curve')
d.line([(9,171),(56,145),(116,80),(175,41),(225,19)],width=3,fill=(255,223,150,238))
# Gilded feather eyes following the arc of the wing.
for x,y,r in [(187,43,5),(190,71,6),(194,100,7),(178,130,6),(143,159,4)]:
    d.polygon([(x-r*2,y+3),(x-2,y-r),(x+r*2,y-3),(x+2,y+r)],fill=(23,82,151,237),outline=(255,218,133,255),width=2)
    d.ellipse((x-2,y-2,x+2,y+2),fill=(235,255,255,255))
fg=Image.alpha_composite(haze(fg,6),fg).resize((128,128),Image.Resampling.LANCZOS)
put(fg,'wing')
