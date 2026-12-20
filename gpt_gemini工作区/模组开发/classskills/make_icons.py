"""Draw the class skill set with Pillow. Run from any directory."""
from pathlib import Path
from math import cos,sin,pi,hypot
import json
from PIL import Image,ImageDraw,ImageFilter,ImageFont,ImageColor
here=Path(__file__).resolve().parent
out=here/'src/main/resources/assets/classskills/textures/gui/skills'
out.mkdir(exist_ok=True,parents=True)
cats=here.parents[2]/'global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/categories'
D='#101027'; W='#fffce4'; G='#ffd147'; O='#ff9e2c'; R='#ff3548'; A='#a45cff'
B='#4bdfff'; E='#3fe088'; H='#fff0a8'; J='#4eff9f'; C='#7af0ff'; I='#b4d9f2'
S=8
def mix(c,f):
    return tuple(int(i*f) for i in ImageColor.getrgb(c))
def xy(x,y):return (round((x+6)*S),round((y+6)*S))
def line(c,w,*pts):
    d.line([xy(*p) for p in pts],c,round(w*S),joint='curve')
def poly(c,*pts,b=.9):
    d.polygon([xy(*p) for p in pts],c)
    if b:line(D,b,*pts,pts[0])
def disk(x,y,r,c,b=.9):
    d.ellipse((*xy(x-r,y-r),*xy(x+r,y+r)),c,D,round(b*S))
def arc(c,x=16,y=16,r=13,h=None,rot=0,start=0,end=360,w=1.35):
    h=h or r
    path=[]
    for i in range(81):
        a=(start+(end-start)*i/80)*pi/180
        u,v=r*cos(a),h*sin(a)
        path.append((x+u*cos(rot)-v*sin(rot),y+u*sin(rot)+v*cos(rot)))
    line(D,w+1,*path);line(c,w,*path)
def star(x,y,r,c=W,n=4,f=.31):
    pts=[]
    for i in range(2*n):
        a=i*pi/n; k=r*(f if i%2 else 1)
        pts.append((x+sin(a)*k,y-cos(a)*k))
    poly(c,*pts,b=.5 if r>4 else 0)
    if r>4:star(x,y,r*.55,W,4)
def gem(x,y,r,c):
    top=(x,y-r); l=(x-r*.76,y); bot=(x,y+r); rt=(x+r*.76,y)
    poly(c,top,l,bot,rt)
    poly(mix(c,.51),l,bot,rt,(x,y+1),b=0)
    poly(W,l,top,(x-r*.22,y-1),b=0)
    poly(c,top,rt,bot,(x+r*.24,y),b=0)
    star(x,y,r*.35)
def wings(c,y=7):
    for s in (-1,1):
        for j in (2,1,0):
            x=16+s*(15-1.5*j); t=y+j*5
            poly(c,(16,y+8),(x,t),(x-s*2,t+5),(16+s*5,t+9),(16,y+15))
            line(W,.9,(x-s*1.6,t+1.7),(16+s*5,t+6))
def heart(c,r=11,y=16,rim=None):
    def p(u,v):return (16+u*r,y+v*r)
    pts=[(0,-.49),(.34,-.81),(.73,-.78),(1,-.43),(.94,.06),(0,1),(-.94,.06),(-1,-.43),(-.73,-.78),(-.34,-.81)]
    if rim:line(rim,3.8,*[p(*q) for q in pts+[pts[0]]])
    poly(c,*[p(*q) for q in pts])
    poly(mix(c,.6),p(-.9,.04),p(0,.92),p(.92,.04),p(.9,-.42),p(.51,.07),p(0,.35),b=0)
    poly(mix(c,.82),p(0,.92),p(.55,.2),p(0,.36),b=0)
    line(W,1.7,p(-.75,-.28),p(-.56,-.55),p(-.33,-.5))
def crown():
    poly(G,(7,3),(13,7),(16,1),(19,7),(25,3),(22,11),(10,11))
    line(W,1,(10,9),(22,9));gem(16,7,2.6,R)
def cross(c,x=16,y=16,r=8):
    a=r*.37
    line(D,2*a+1.8,(x-r,y),(x+r,y));line(D,2*a+1.8,(x,y-r),(x,y+r))
    line(c,2*a,(x-r,y),(x+r,y));line(c,2*a,(x,y-r),(x,y+r))
    line(W,1.2,(x-r+.6,y-a+.8),(x+r-.6,y-a+.8))
def shield(c,hue,x=16,y=16,r=13,rim=G):
    def p(u,v):return (x+r*u,y+r*v)
    for k,col in [(1,rim),(.78,c)]:
        poly(col,*[p(u*k,v*k) for u,v in [(0,-1),(.86,-.76),(.75,.35),(0,1),(-.75,.35),(-.86,-.76)]])
    poly(hue,p(0,-.74),p(.61,-.54),p(.53,.23),p(0,.71),b=0)
    line(W,1.2,p(-.77,-.68),p(0,-.91),p(.73,-.69))
    line(D,.8,p(0,-.7),p(0,.7))
def weapon(c=I,s=1,w=3,axe=False):
    def p(x,y):return (16+s*(x-y)*.707,16+(x+y)*.707)
    line(D,4.2,p(0,17),p(0,-10));line('#995135',2.5,p(0,16),p(0,-10))
    if axe:
        for side in (-1,1):
            poly(c,*[p(x*side,y) for x,y in [(0,-12),(10,-16),(12,-7),(9,0),(6,-5),(0,-6)]])
            line(W,1.4,p(9*side,-14),p(10*side,-7),p(9*side,-3))
        gem(*p(0,-9),3,G)
    else:
        poly(c,p(0,-18),p(w,-11),p(w,7),p(-w,7),p(-w,-11))
        poly(mix(c,.52),p(0,-17),p(w-.45,-11),p(w-.45,7),p(0,7),b=0)
        line(W,1.2,p(-w+.9,-10),p(-w+.9,6))
        poly(G,p(-6,4),p(0,6),p(6,4),p(5,8),p(0,10),p(-5,8))
        gem(*p(0,7),2.6,c)
def arrow(a,b,c,sz=1):
    x,y=b; u,v=(x-a[0]),(y-a[1]); l=hypot(u,v);u/=l;v/=l
    def p(m,k):return x+sz*(-m*u-k*v),y+sz*(-m*v+k*u)
    line(D,3.6*sz,a,b);line(c,2*sz,a,b)
    for s in (-1,1):
        poly(c,p(l/sz-6,0),p(l/sz-3,s*3),p(l/sz+2,s*3),a,b=.55)
    poly(c,b,p(10,5),p(7,0),p(10,-5))
    line(W,1,p(2,0),p(8,-3))
def boot(c,k):
    wings(k,5)
    poly(c,(9,4),(23,4),(19,17),(28,21),(29,26),(7,26),(7,21),(10,13))
    poly(mix(c,.45),(8,24),(12,9),(16,9),(15,18),(25,23),b=0)
    line(W,2,(8,25),(28,25));line(G,3,(8,8),(23,8));star(17,16,5)
def flame(c):
    poly(c,(16,30),(8,27),(4,19),(9,9),(11,16),(16,1),(22,11),(23,16),(27,12),(28,21),(24,28))
    poly(O,(16,29),(10,24),(12,17),(15,20),(19,10),(23,23),(20,28),b=0)
    star(17,23,5)
def eye(c):
    poly(c,(1,14),(10,8),(20,7),(31,14),(21,23),(12,24))
    poly(W,(4,14),(15,11),(28,14),(17,21),(11,20))
    disk(16,15,6,c);gem(16,15,4,D)
def target(c,r=11):
    arc(c,r=r,w=2)
    for i in range(4):
        a=i*pi/2
        line(c,2.6,*[(16+t*cos(a),16+t*sin(a)) for t in (r-4,r+3)])
def bow(c):
    line(W,1.3,(4,3),(4,28),(29,28))
    poly(c,(2,2),(13,3),(23,9),(29,19),(30,30),(25,23),(21,14),(12,8),(7,7))
    line(W,1.1,(9,3.8),(18,7),(24,12),(28,21))
    arrow((5,27),(30,2),G if c==E else W,.86)
def snow(x,y,r):
    for i in range(6):
        a=i*pi/3
        line(C,2,(x,y),(x+r*sin(a),y+r*cos(a)))
    star(x,y,r*.76,W,6)
def person(x,y,c):
    poly(c,(x-6,y+16),(x-4,y+3),(x,y),(x+4,y+3),(x+6,y+16))
    disk(x,y,4.7,c);line(W,.95,(x-3,y-1),(x-1,y-3))
def leaves(c):
    for s in (-1,1):
        poly(c,(16,29),(16+s*12,23),(16+s*15,11),(16+s*7,16))
        line(H,1,(16+s*3,26),(16+s*12,17))
def armor(c):
    poly(c,(1,10),(6,3),(11,3),(16,9),(21,3),(26,3),(31,10),(28,16),(25,14),(26,26),(16,30),(6,26),(7,14),(4,16))
    poly(mix(c,.43),(7,11),(16,16),(25,11),(23,24),(16,27),(9,24))
    line(W,1.4,(4,10),(8,5),(16,12),(24,5),(28,10))
    line(G,2,(8,18),(16,23),(24,18))
def drop(x,y,r):
    poly(R,(x,y-r),(x+r*.68,y+.3*r),(x,y+r),(x-r*.68,y+.3*r))
    star(x-1,y+1,r*.43)

def warrior(k):
    if k=='root':
        weapon(O);weapon(G,-1);disk(16,17,9,O);disk(16,17,7,'#8c6a4a');star(16,17,6,G)
    elif k=='signature':
        shield('#8c6a4a',O,11,18,11);weapon(I,-1);arc(G,r=13,start=4,end=102,w=2);star(19,13,9,G,7)
    elif k=='active_1':
        shield('#8c6a4a',O,r=14);gem(16,15,7,H);arc(G,y=19,h=5,r=15,start=325,end=555,w=2)
    elif k=='active_2':
        for x in (3,10,22,30):line(O,2,(15,20),((x+15)/2,26),(x,24),(x-2,30))
        for p in [(4,10),(7,17),(26,20)]:gem(*p,4,B)
        weapon(O,-1,axe=True);star(14,21,6)
    elif k=='active_3':
        for y in (9,16,23):line(O,2.3,(2,y),(19,y-2))
        for x,c in [(6,R),(14,G)]:
            poly(c,(x,3),(x+17,14),(x-2,29),(x+5,15))
        line(W,1.6,(17,7),(28,14),(16,23))
    elif k=='active_4':
        poly(R,(2,2),(21,14),(30,29),(12,17));weapon(R,w=5);drop(22,24,5);star(15,15,5)
    elif k=='dmg_1':weapon()
    elif k=='dmg_2a':weapon(B,-1,5);star(4,19,4)
    elif k=='dmg_2b':armor(I);weapon(O,axe=True);star(13,17,6,G)
    elif k=='dmg_3':arc(O,w=2);weapon(O,axe=True);weapon(G,-1,axe=True);star(16,16,5)
    elif k=='lifesteal':
        arc(R,h=8,rot=.61);weapon(I);drop(7,9,6);drop(24,23,7)
    elif k.startswith('hp'):
        if k=='hp_3':flame(R);crown()
        heart(R,10 if k=='hp_3' else 11,19 if k=='hp_3' else 16,None if k=='hp_1' else G)
    elif k.startswith('res'):
        shield(I,A,rim=G if k=='res_2' else '#8c6a4a')
        if k=='res_2':gem(16,15,6,G);star(25,6,5)
    elif k=='titan':star(16,15,16,O,10);armor(G);shield(I,A,y=17,r=9);heart(R,5)
def mage(k):
    if k=='root':
        arc(A,rot=-.6,h=9,w=2);line(G,3,(5,29),(21,10));disk(20,11,9,G);gem(20,10,9,A);star(26,5,5)
    elif k=='signature':
        arc(B,h=6,rot=-.6)
        poly(A,(7,5),(25,5),(18,16),(25,27),(7,27),(14,16))
        for y in (5,27):line(G,3,(5,y),(27,y))
        star(16,16,6);arc(B,h=6,rot=-.6,start=5,end=153)
    elif k=='active_1':
        person(23,9,A);line(A,2,(3,6),(16,6));line(B,2,(4,12),(15,12));snow(11,19,11)
    elif k=='active_2':
        disk(16,16,12,A);disk(16,16,9,'#342185');disk(16,16,6,D)
        arc(B,h=5,rot=-.48,r=16,w=2);arc(W,h=5,rot=-.48,r=13,start=7,end=144)
        star(6,8,4)
    elif k=='active_3':
        disk(16,16,14,'#46359c');arc(B,r=14);star(16,16,13,'#ffe47a',12,.54);gem(16,16,7,A)
    elif k=='active_4':
        for i in range(-2,3):
            x=16+i*6.6;y=5+2.4*abs(i)**1.7
            poly(A,(16+i*2,29),(x-3,y),(x+3,y));star(x,y,5,W)
    elif k=='dmg_1':
        disk(16,16,11,'#532287');disk(15,14,9,A,0);star(12,11,5)
    elif k=='dmg_2a':
        for i,c in enumerate([A,B,W]):
            pts=[(2+j,12+i*4+5*sin(j*.23+i*.25)) for j in range(29)]
            line(c,3.6-i*.65,*pts)
        gem(25,10,6,A)
    elif k=='dmg_2b':
        for x,y,c in [(7,20,B),(25,20,O),(16,10,A)]:gem(x,y,9,c)
        star(16,20,7)
    elif k=='dmg_3':arc(A,r=12,w=2);eye(A);star(16,14,4,G)
    elif k=='dmg_4':
        star(16,16,16,G,8);disk(16,16,10,A);arc(B,h=6,rot=.54,r=16);arc(H,h=6,rot=-.54,r=16);gem(16,16,9,A)
    elif k=='mres_1':gem(16,16,15,B);shield(A,'#4a46c4',r=10,rim=C);star(16,15,5)
    elif k=='speed_1':boot(A,B)
    elif k.startswith('hp'):
        if k=='hp_3':arc(A,r=13,w=2);wings(C,1)
        heart(A,10,16,None if k=='hp_1' else C);gem(16,17,5,B if k=='hp_1' else H)
        if k!='hp_1':star(24,8,5)
def archer(k):
    if k=='root':bow(E)
    elif k=='signature':
        target(G,10);arrow((2,26),(30,5),E,.87)
        for x in range(14,30,4):line(W,1.5,(x,25),(x,29))
    elif k=='active_1':
        wings(E,2)
        for x in [6,16,26]:star(x,24,6,C,4,.49)
    elif k=='active_2':eye(G);target(R,10);star(16,15,4,R)
    elif k=='active_3':
        for x,y in [(10,20),(19,14)]:arc(E,x,y,r=9,h=4,rot=.96,w=2)
        line(G,5,(2,25),(26,8));arrow((4,24),(31,3),W,1.04);star(21,10,5)
    elif k=='active_4':
        for i in range(3):arrow((12+i*9,2),(2+i*9,25+i*2),E if i!=1 else C,.91)
    elif k=='dmg_1':arrow((4,28),(29,3),I)
    elif k=='dmg_2a':
        line(E,2,(2,18),(16,6));line(G,2,(12,29),(26,16));arrow((4,28),(29,3),E)
    elif k=='dmg_2b':arrow((3,20),(22,1),E,.89);arrow((11,29),(30,10),G,.89)
    elif k.startswith('crit'):
        if k=='crit_2':star(16,16,16,R,8,.53)
        target(G);star(16,16,8 if k=='crit_2' else 5,R if k=='crit_1' else H)
    elif k=='dmg_3':heart(R,10);arrow((2,25),(30,5),G,.84)
    elif k=='dmg_4':arc(E,w=2);bow(G);star(24,8,7,H)
    elif k=='hp_1':leaves(E);heart(R,9,13)
    elif k=='hp_2':wings(E);heart(E,9,16,G);star(17,15,5)
    elif k=='vel_1':
        for x in [5,10,15]:line(C,1.7,(22,2),(x,16),(22,30))
        arrow((3,16),(30,16),E)
    elif k=='speed_1':boot(E,C)
def support(k):
    if k=='root':wings(H,4);disk(16,16,10,G);cross(W,r=8);gem(16,16,3,J)
    elif k=='signature':person(22,9,C);shield(H,O,11,19,11);cross(W,11,18,5)
    elif k=='active_1':
        shield(H,'#5ce1ff',r=14);gem(16,15,8,W);arc(G,h=5,r=16,rot=-.36,start=-20,end=202,w=2);star(24,5,5)
    elif k=='active_2':
        arc(C,r=14,rot=-.6,start=170,end=376,w=2.6);star(8,22,7,H);cross(J,20,11,8)
        for i in range(3):arc(A,15+i*5,27-i*2,4,2.6,-.6,w=1.6)
    elif k=='active_3':wings(G);weapon(H);weapon(H,-1);flame(R)
    elif k=='active_4':
        for i in range(8):arc(H,r=12,start=i*45,end=i*45+24,w=1.6)
        star(16,16,5,H)
    elif k.startswith('hp'):
        if k=='hp_2':leaves(J)
        if k=='hp_3':wings(H)
        if k=='hp_4':star(16,16,16,H,12,.58);arc(G,r=13,w=2)
        heart(G,10,14 if k=='hp_2' else 16,H if k=='hp_4' else None);cross(J,r=5)
    elif k.startswith('dmg'):
        if k=='dmg_2':star(16,16,16,H,10,.64)
        weapon(H,-1);bow(G);line(W,2,(16,27),(16,6));gem(16,7,6,J)
        if k=='dmg_2':star(16,16,7,G)
    elif k.startswith('res'):
        shield(H,B)
        if k=='res_2':shield(J,C,r=9,rim=W);star(16,16,6)
    elif k.startswith('mit'):
        if k=='mit_2':arc(G,r=14,w=2);star(16,16,16,H,6)
        gem(16,16,13,C);gem(16,16,8,H)
    elif k=='speed_1':boot(G,J)
    elif k=='aegis':star(16,16,17,G,12,.62);shield(H,O,r=12);cross(W,r=7);star(16,15,4,J)

def finish(empty):
    box=im.getbbox()
    assert box
    l,t,r,b=box
    span=max(r-l,b-t,29*S)
    tile=Image.new('RGBA',(span+4*S,)*2)
    tile.paste(im.crop(box),((tile.width-r+l)//2,(tile.height-b+t)//2))
    edge=tile.getchannel('A').filter(ImageFilter.MaxFilter(15))
    result=Image.new('RGBA',tile.size,D)
    result.putalpha(edge)
    result.alpha_composite(tile)
    result=result.resize((60,60),Image.Resampling.LANCZOS)
    result.putalpha(result.getchannel('A').point(lambda x:0 if x<7 else int(.62*x) if empty else x))
    pic=Image.new('RGBA',(64,64))
    pic.paste(result,(2,2))
    return pic
board=Image.new('RGB',(1060,1080),'#0d1020')
g=ImageDraw.Draw(board)
def label(x,y,s,c,size=16):
    font=ImageFont.truetype('C:/Windows/Fonts/msyhbd.ttc',size)
    g.text((x,y),s,font=font,anchor='mm',fill=c)
for row,(job,draw,color,cn) in enumerate([('warrior',warrior,O,'战士'),('mage',mage,A,'法师'),('archer',archer,E,'弓箭手'),('support',support,H,'辅助')]):
    nodes=json.loads((cats/job/'definitions.json').read_text(encoding='utf-8-sig'))
    order=['root_'+job,job+'_signature']+[job+'_active_'+str(i) for i in range(1,5)]
    order+=[key for key in nodes if key not in order]
    y=row*270
    label(50,y+27,cn,color,22)
    label(150,y+28,job.upper(),color,14)
    g.line((223,y+28,670,y+28),'#31364c',1)
    label(707,y+27,"16 px","#909bb6",12)
    for i,key in enumerate(order):
        im=Image.new('RGBA',(44*S,44*S))
        d=ImageDraw.Draw(im)
        k='root' if key.startswith('root_') else key[len(job)+1:]
        draw(k)
        pic=finish(key=='support_active_4')
        pic.save(out/(key+'.png'))
        x=65+i%9*116
        top=y+88+i//9*107
        g.rounded_rectangle((x-55,top-36,x+55,top+64),9,fill='#1b2036' if i<6 else '#171b2d')
        board.paste(pic,(x-32,top-35),pic)
        title=nodes[key]['title'].replace('转职：','').replace('职业被动：','').replace('辅助主动·预留槽位(空)','预留槽位')
        title=title.split(" · ")[-1].replace("（空）","")
        label(x,top+43,title,color if i<6 else '#d7dbf0',min(15,105//len(title)))
        if 2<=i<6:
            tiny=pic.resize((16,16),Image.Resampling.NEAREST)
            board.paste(tiny,(755+76*(i-2),y+19),tiny)
board.save(here/'技能图标总览.png')
