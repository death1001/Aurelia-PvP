"""Second architectural pass. Inputs use the same local elevations as build.py (+64 at export)."""
from math import hypot, pi, sin, cos, atan2, sqrt, ceil
import random

def detail(world):
    globals().update({k:v for k,v in world.items() if not k.startswith('_')})
    global quartz,cap,cornice,iv,roof,royal,sky,aqua,sea,azalea,bush,fern,bark,chain,fence,ochre,cream,shade,prism
    quartz,cap,cornice,iv,roof,royal,sky,aqua,sea,azalea,bush,fern,bark,chain,fence,ochre,cream,shade,prism=map(block,
        ('quartz_pillar chiseled_quartz_block quartz_slab[type=top] smooth_sandstone_slab '
         'blue_wool blue_terracotta light_blue_stained_glass light_blue_concrete prismarine_bricks '
         'flowering_azalea_leaves[persistent=true] azalea_leaves[persistent=true] birch_leaves[persistent=true] '
         'stripped_spruce_log chain dark_oak_fence yellow_terracotta white_concrete gray_concrete dark_prismarine').split())
    rng.seed(386)
    landscape()
    plaza()
    # Isolate the high island, then place it 14m closer for the standard eight-chunk view.
    local=V[162:256,222:288,190:355]
    prior=local.copy()
    skyhall()
    changed=local!=prior
    moved=local[changed].copy()
    local[:]=prior
    V[162:256,236:302,190:355][changed]=moved
    arena()
    ascent()
    grounds()
    assert not V[256:].any(), 'dimension ceiling'

def square(x,y,z,r,b,h=1):
    box(x-r,y,z-r,x+r,y+h-1,z+r,b)

def post(x,y,z,h,wide=False):
    # A moulded plinth, fluted shaft and projecting capital
    for j,b in [(1,trim),(2,brick),(h-2,brick),(h-1,white),(h,gold)]:
        square(x,y+j,z,1,b)
    box(x,y+3,z,x,y+h-3,z,quartz)
    for X,Z in circle(x,z,1,4):
        put(X,y+2,Z,cap)
        put(X,y+h-2,Z,cap)
        if wide:box(X,y+3,Z,X,y+h-3,Z,quartz)
    if wide:
        square(x,y+1,z,2,rail)
        square(x,y+1,z,1,trim)
        square(x,y+h,z,2,cornice)
        square(x,y+h,z,1,white)
        for X,Z in circle(x,z,1,4):put(X,y+3,Z,gold)

def vault(x,y,z,dx,dz,w,h):
    for k in range(-w,w+1):
        X,Z=x+dx*k,z+dz*k
        j=round(h-w+sqrt(w*w-k*k))
        box(X-dz,y+j,Z-dx,X+dz,y+h+1,Z+dx,brick)
        for s in [-1,1]:
            put(X+s*dz,y+j,Z+s*dx,white)
            put(X+s*dz,y+j-1,Z+s*dx,cornice)
            put(X+s*dz,y+h+2,Z+s*dx,rail)
        if k==0:
            put(X,y+j-1,Z,gold)
            put(X,y+j-2,Z,light)

def cupola(x,y,z,r,color=None):
    color=color or navy
    for j,b,d in [(-2,white,0),(-1,brick,0),(0,rail,1),(0,white,0),(1,gold,0)]:
        disc(x,y+j,z,r+d,b,1,r-2)
    height=round(r*.86)
    for j in range(height+1):
        a=r*sqrt(max(0,1-(j/(height+.25))**2))
        for u in range(-ceil(a),ceil(a)+1):
            for v in range(-ceil(a),ceil(a)+1):
                d=hypot(u,v)
                if d>a+.28:continue
                rib=abs(sin(4*atan2(u,v)))*d<1.78
                b=gold if rib and j<height-1 else (color if color!=navy or d<a-.9 else roof)
                put(x+u,y+2+j,z+v,b)
        for X,Z in circle(x,z,a+.35,8):
            put(X,y+2+j,Z,gold)
    H=y+height+3
    disc(x,H,z,1.6,gold)
    for i,b in enumerate([cap,light,gold,fence]):put(x,H+1+i,z,b)

def rotunda(x,y,z,r,h,color=None):
    disc(x,y,z,r+2,white)
    disc(x,y,z,r+1,brick)
    for X,Z in circle(x,z,r-1,8 if r<=8 else 12):post(X,y,Z,h)
    disc(x,y+h,z,r,brick)
    cupola(x,y+h+2,z,r,color)

def cypress(x,y,z,h):
    box(x,y+1,z,x,y+h-2,z,bark)
    for j in range(2,h+1):
        r=min((h-j)*.25+0.4,1.6 if h<13 else 2.1,j*.75)
        disc(x,y+j,z,r,tree)
        if 2<j<h-2:
            for X,Z in circle(x,z,max(1,r-.45),5):
                if rng.random()<.44:put(X,y+j,Z,leaf)

def shrub(x,y,z,r=2):
    disc(x,y,z,r+.8,white)
    disc(x,y,z,r,moss)
    for X,Z in circle(x,z,r,12):
        put(X,y+1,Z,rng.choice([leaf,azalea,bush,fl,rose]))
    put(x,y+1,z,azalea)

def festoon(x,y,z,n):
    for j in range(n):
        put(x,y-j,z,azalea if rng.random()<.15 else bush)

def landscape():
    # Stone toes, vegetated shelves and hanging tapering vines break up vertical cliffs.
    for x,y,z,a,b,p,depth in isles:
        for i in range(80):
            t=2*pi*i/80
            u,v=cos(t),sin(t)
            d=((abs(u)/a)**p+(abs(v)/b)**p)**(-1/p)
            X,Z=round(x+u*d),round(z+v*d)
            h=y-rng.randint(4,10)
            r=rng.randint(2,5)
            for j in range(1,r*2+1):
                disc(X,h-j,Z,r*(1-j/(r*2)),rng.choice([rock,tuff,andes]))
            disc(X,h,Z,r,moss)
            for _ in range(4):
                U,W=X+rng.randint(-1,1),Z+rng.randint(-1,1)
                put(U,h+1,W,rng.choice([azalea,bush,tree,leaf]))
            if i%3:
                festoon(X+round((r-.5)*u),h,Z+round((r-.5)*v),rng.randint(4,15))
    for x,y,z,a in satellites:
        if a>=7:
            for X,Z in circle(x,z,a-3,5):shrub(X,y,Z,1)
    # Floating crystal shards under cliffs
    for x,y,z in [(-38,121,28),(41,120,31),(141,115,95),(-86,124,142),(-147,124,-31),(97,123,-37)]:
        for j in range(-5,6):
            disc(x,y+j,z,(5-abs(j))*.45,cyan if j%3 else light)

def plaza():
    # Open plaza: the compass lies in front of the fountain, fully visible from the landing.
    disc(0,161,0,54,air,48)
    for r,b in [(55,trim),(54,white),(52,brick),(50,gold),(49,white),(46,brick),(43,white),(39,trim),(38,white)]:
        disc(0,160,0,r,b)
    for x in range(-53,54):
        for z in range(-53,54):
            r=hypot(x,z)
            if r>53:continue
            if abs(z)<=4 or abs(x)<=4 or (z>0 and abs(abs(x)-z*.933)<5):
                put(x,160,z,brick)
                if abs(z)==4 or abs(x)==4 or abs(abs(abs(x)-z*.933)-4)<.5:put(x,160,z,gold)
            if r>52 and abs(z)>7 and abs(x)>8 and (z<0 or abs(abs(x)-z)>13):
                put(x,161,z,white)
                put(x,162,z,rail)
    # Reconnect road gradients and parapets at the lip
    for road in roads[:5]:bridge(*road)
    for X,Z in circle(0,0,50,32):
        if abs(X)>9 and abs(Z)>8 and (Z<0 or abs(abs(X)-Z)>12):shrub(X,160,Z)
    for r,b in [(17,trim),(16.1,gold),(15,navy),(14.1,white),(10,brick),(9.2,white)]:
        disc(0,160,15,r,b)
    for x in range(-16,17):
        for z in range(-16,17):
            a=atan2(z,x)
            n=round(a*4/pi)
            r=hypot(x,z)
            d=a-n*pi/4
            if abs(sin(d))*r<.235*((16 if n%2==0 else 12)-r):
                put(x,160,z+15,gold if d>=0 else navy)
    disc(0,160,15,2.4,gold)
    put(0,160,15,light)
    # Clear water basin, rising spring, single faceted pendant
    for r,b in [(11,trim),(10,white),(9,gold),(8,sea),(7,light)]:disc(0,160,-11,r,b)
    disc(0,161,-11,9,white)
    disc(0,161,-11,8,water)
    disc(0,162,-11,9,rail,1,8)
    disc(0,161,-11,3.5,sea,3)
    disc(0,164,-11,3,white)
    disc(0,164,-11,2.6,water)
    for X,Z in circle(0,-11,3,8):
        box(X,162,Z,X,164,Z,sky)
    for j in range(-8,9):
        r=round((8-abs(j))*.63)
        for u in range(-r,r+1):
            for v in range(-r,r+1):
                d=abs(u)+abs(v)
                b=light if d<r else cyan if u*v==0 or u*v>0 else (sky if j>0 else glass)
                put(u,175+j,-11+v,b)
    for x in [-12,12]:
        for z in [-19,-4]:
            for j,b,r in [(1,base,2),(2,dark,2),(3,trim,2),(4,gold,1),(5,white,1),(13,cap,1),(14,gold,1)]:
                square(x,160+j,z,r,b)
            square(x,166,z,1,quartz,7)
            for X,Z in circle(x,z,2,4):put(X,162,Z,light)
            for j,b in enumerate([white,white,gold,light,gold,fence]):put(x,175+j,z,b)
    for s in [-1,1]:
        for j in (6,13,21,28):
            shrub(s*19,160,j)
        for k in range(-3,4):
            put(s*15,160,15+k,navy if k else light)
    gate()
    for s in (-1,1):
        gallery(s)
        rotunda(s*22,160,-38,7,13)
        for X,Z in [(18,30),(19,-22),(30,-31),(11,-44),(40,22),(42,-23),(31,18),(31,-19)]:
            shrub(s*X,160,Z)
            cypress(s*X,160,Z,rng.randint(10,16))
        for X,Z in [(16,4),(16,20),(11,32),(8,-33),(34,5),(34,-5)]:lamp(s*X,160,Z)
        for z in [-26,-16,-6,6,16,26]:
            shrub(46*s if abs(z)<20 else 40*s,160,z,2)


def gate():
    # Raised axial landing with a six-step flight, blue runner and side lanterns.
    for z in range(32,53):
        h=min(6,(z-30)//2)
        w=13 if z<46 else 10
        box(-w,161,z,w,160+h,z,brick)
        for x in range(-w,w+1):
            put(x,160+h,z,navy if abs(x)<=2 else gold if abs(x) in [3,w-1] else white)
            if z%2==1 and z<43:put(x,161+h,z,rail)
        if z>=43:
            for x in [-9,9]:put(x,167,z,rail)
    box(-11,166,52,11,166,52,trim)
    box(-11,167,52,11,167,52,white)
    box(-11,168,52,11,168,52,rail)
    for s in [-1,1]:
        for z in [34,38,42]:lamp(10*s,160+(z-30)//2,z)
        for z in (36,47):
            for x in [9,19]:post(x*s,160,z,26,True)
            vault(14*s,160,z,1,0,5,25)
            cypress(16*s,160,z-2 if z==36 else z+2,14)
        for x in (9,19):vault(x*s,160,41,0,1,6,25)
        for x in (17,21):
            shrub(s*x,160,34)
        for j in range(4):
            box(s*16-3,161+j,38+j*2,s*16+3,161+j,39+j*2,white)
        box(14*s-5,186,35,14*s+5,187,48,brick)
        rotunda(s*16,187,41,5,7)
    for z in (36,47):
        vault(0,160,z,1,0,9,26)
        for x in (-9,9):flag(x,182,z+(-2 if z==36 else 2),blue)
    box(-10,187,35,10,188,48,white)
    rotunda(0,188,41,11,8)
    for s in [-1,1]:
        for j in (36,47):
            for x in range(10,19):
                put(s*x,188,j,bush if x%3 else azalea)
            festoon(s*18,188,j+(-1 if j==36 else 1),6)

def gallery(s):
    for side in (-1,1):
        # Two levels: bright display niches below and a garden loggia above.
        first,last=6*side,26*side
        z0,z1=sorted((first,last))
        X=s*33
        box(X-6,160,z0,X+6,160,z1,trim)
        for x in [27,39]:
            for z in (6,16,26):post(x*s,160,z*side,11)
            for z in (11,21):vault(x*s,160,z*side,0,1,5,11)
        for z in (6,26):vault(X,160,z*side,1,0,6,11)
        box(X-7,172,z0-1,X+7,172,z1+1,white)
        box(X-7,173,z0-1,X+7,173,z1+1,rail)
        box(X-6,173,z0,X+6,173,z1,brick)
        for k,z in enumerate((11,21)):
            Z=z*side
            b=[teal,purple,green,red][k+(side+1)] if s<0 else navy
            flag(s*37,170,Z,b,0,1)
            for j in range(4):
                box(s*(28-j),169-j//2,Z-3,s*(28-j),169-j//2,Z+3,navy if j!=2 else blue)
            for i in range(-3,4):put(s*25,167,Z+i,gold if abs(i)==3 else blue)
            for u in [-3,3]:
                box(27*s,165,Z+u,27*s,168,Z+u,chain)
                put(27*s,164,Z+u,light)
            box(29*s-1,161,Z-3,29*s+1,161,Z+3,base)
            box(29*s-1,162,Z-3,29*s+1,162,Z+3,trim)
            for i in (-2,0,2):
                put(29*s,162,Z+i,gold)
                put(29*s,163,Z+i,cap)
                put(29*s,164,Z+i,light if i==0 else b)
            for z2 in range(-4,5):
                put(26*s,174,Z+z2,azalea if z2%3==0 else bush)
            festoon(s*26,174,Z+3*side,4)
        for X2 in [27,39]:
            for z in [6,26]:cypress(s*X2,173,z*side,9)
        rotunda(X,173,16*side,8,10)
        for z in [6,16,26]:
            shrub(s*24,160,z*side)
        for x in [41,43]:
            for z in (10,17):cypress(x*s,160,z*side,10+(x-41)*2)

def skyhall():
    # High ceremonial sanctuary north of the hub. The pedestrian bridge passes beneath.
    x,y,z=0,196,-82
    island(x,y,z,44,27,2,23)
    # Group the stairs and drum on a receding three-tier stylobate.
    for j in range(4):
        for k in range(-23+j,24-j):
            w=int((40-j*2)*sqrt(1-(k/(24-j))**2))
            box(-w,y+j,z+k,w,y+j,z+k,white if j%2==0 else brick)
    for k in range(9):
        box(-7,y+3,z+13+k,7,y+3+(8-k)//2,z+13+k,white)
        if k%2:box(-7,y+4+(8-k)//2,z+13+k,7,y+4+(8-k)//2,z+13+k,rail)
    for s in [-1,1]:
        for u in [8,19,30]:
            for Z in [-89,-71]:post(s*u,199,Z,13,True)
        for Z in [-89,-71]:
            for X in (13,25):vault(s*X,199,Z,1,0,6,13)
        flag(19*s,211,-69,navy)
        box(19*s-12,213,-90,19*s+12,213,-70,white)
        for u in range(9,31):
            put(u*s,214,-70,bush if u%4 else azalea)
        for X in [14,24,29]:cypress(X*s,213,-72,9)
        rotunda(s*30,213,-81,6,9)
        for Z in [-93,-71,-66]:
            cypress(32*s if Z!=-66 else 20*s,196,Z,12)
        for u in [9,15,24,30]:
            Z=-82+int(27*sqrt(1-(u/44)**2))
            festoon(u*s,196,Z,5+u%7)
        # Side shrines connected by thin arched aqueducts.
        island(65*s,201,-85,11,10,2,17)
        rotunda(65*s,201,-85,5,8)
        for X in (39,51):
            vault(s*(X+6),189,-85,1,0,6,10)
            post(s*X,188,-85,12)
        box(48*s-11,201,-87,48*s+11,201,-83,white)
        for Z in (-83,-87):box(48*s-11,202,Z,48*s+11,202,Z,rail)
        for X in (10,17,31):
            Z=-82+int(27*sqrt(1-(X/44)**2))
            for u in [-1,0,1]:box(X*s+u,171+abs(u)*5,Z,X*s+u,196,Z,ice if u==0 else sky)
    for s in [-1,1]:
        for k in range(4,41):
            Z=z+int(27*sqrt(1-(k/44)**2))
            put(k*s,196,Z,bush if k%5 else azalea)
            if k%4:festoon(k*s,195,Z+1,2+k%7)
            if k%6==0:cypress(k*s,196,Z-1,7+k%5)
        for X in [11,23,34]:
            shrub(s*X,196,z+int(27*sqrt(1-(X/44)**2))-2)
        for X in [12,21,27]:
            cypress(X*s,199,-68,11+X%4)
        for X in [48,53,60]:
            festoon(X*s,200,-83,3+X%3)
    for z2 in [-90,-69]:
        for X in [-10,10]:post(X,199,z2,19,True)
        vault(0,199,z2,1,0,10,19)
        for s in [-1,1]:flag(10*s,216,z2+2,navy)
    for X in [-10,10]:vault(X,199,-80,0,1,11,19)
    disc(0,219,-80,14,white)
    rotunda(0,219,-80,14,9)


def arena():
    # Keep 75 blocks in every direction clear for impact testing.
    for x in range(-97,98):
        for dz in range(-97,98):
            r=hypot(x,dz)
            z=dz-192
            if 77<=r<=96.5:
                box(x,153,z,x,191,z,air)
                put(x,152,z,grass if r>82 else trim)
                if 78<=r<80 and not (dz>0 and abs(x)<7) and not (x<-72 and abs(dz-18)<9):
                    box(x,153,z,x,155,z,dark)
                    put(x,156,z,rail)
                    if abs(sin(16*atan2(dz,x)))<.15:
                        box(x,153,z,x,155,z,white)
                        put(x,156,z,gold)
                if dz>18 and abs(x)>7 and 80<=r<=96:
                    tier=int((r-80)//2)
                    y=153+tier
                    lane=abs(sin(8*atan2(x,dz)))*r<13
                    box(x,152,z,x,y,z,brick)
                    put(x,y,z,white if lane or int(r)%2==0 else trim)
                    if int(r)%2==1 and lane:put(x,y+1,z,rail)
                    if r>94:
                        put(x,y+1,z,white)
                        put(x,y+2,z,rail)
            if 8<r<76 and (x==0 or dz==0) and int(r)%10<=2:put(x,152,z,gold)
    for radius in [25,50,75]:
        disc(0,152,-192,radius,gold if radius==50 else white,1,radius-1.2)
    for r,b in [(5,dark),(4,gold),(3,sand)]:disc(0,152,-192,r,b)
    for s in (-1,1):
        for k in range(1,8):
            a=k*pi/18
            X,Z=round(94*sin(a))*s,round(94*cos(a))-192
            lamp(X,161,Z)
            flag(X,158,Z+2,navy)
        rotunda(60*s,160,-126,7,10)
        for X in [12,23,36,48,59,68]:
            Z=-192-int(sqrt(89**2-X**2))
            shrub(X*s,152,Z)
            cypress(X*s,152,Z,rng.randrange(8,15))
        for X in [84]:
            for Z in [-221,-209,-197]:
                shrub(X*s,152,Z)
                if X==84:cypress(X*s,152,Z,11)
    # Broken high colonnade with partial upper arcades and hanging gardens.
    for i in range(-5,6):
        X=i*12
        Z=-277+round((X/12)**2*.91)
        h=18+(i%3)
        if i in (-3,2):
            for j in [-5,4]:post(X+j,152,Z,7+j%4,True)
            continue
        for j in [-6,6]:post(X+j,152,Z,h,True)
        vault(X,152,Z,1,0,6,h)
        for u in range(-6,7):
            put(X+u,154+h,Z,bush if u%3 else moss)
            if rng.random()<.22:festoon(X+u,154+h,Z+1,rng.randint(3,8))
        if i in [-4,-2,-1,1,4]:
            for j in [-6,6]:post(X+j,154+h,Z,13,True)
            vault(X,154+h,Z,1,0,6,13)
            for j in [-5,2,6]:festoon(X+j,169+h,Z+1,rng.randint(3,8))
    # Restore the two paths through the perimeter.
    for road in [roads[0],roads[-1]]:bridge(*road)
    for x in [-9,9]:lamp(x,160,-99)

def grounds():
    box(107,161,-5,119,178,5,air)
    box(111,160,-5,127,160,5,moss)
    # East archery range with covered firing line and backstop.
    for x in (108,130,152,174,196):
        for z in [-77,31,40]:post(x,160,z,12,True)
    for x in (119,141,163,185):
        for z in [-77,31,40]:
            post(x,160,z,12)
            for k in [-6,6]:vault(x+k,160,z,1,0,6,12)
        # Move all supports off the actual firing lanes
        for z in [31,40]:box(x-1,161,z-1,x+1,169,z+1,air)
        flag(x,172,-79,navy)
        box(x-10,161,-78,x+10,171,-78,brick)
        for z in [31,40]:box(x-10,173,z,x+10,173,z,white)
        for j in range(5):
            box(x-11,174+j,30+j,x+11,174+j,41-j,navy if j else gold)
        for z in (-61,-37,-13,11):lamp(x-10,160,z)
    rotunda(152,173,-77,7,8)
    # Compact amphitheatre in the red quarter. Central flat area remains unblocked.
    for x in range(-48,49):
        for z in range(-48,49):
            r=hypot(x,z)
            if not 31<r<=47:continue
            if x<0 and z<0 and abs(x-z)<12:continue
            X,Z=x+112,z+120
            box(X,157,Z,X,182,Z,air)
            y=157+int((r-31)/2)
            box(X,156,Z,X,y,Z,brick)
            if r>45:box(X,y+1,Z,X,y+2,Z,red)
            if int(r)%2==0:put(X,y,Z,rail)
    for X,Z in circle(112,120,44,16):
        if X<112 and Z<120 and abs((X-112)-(Z-120))<12:continue
        post(X,163,Z,11)
        if abs(Z-120)>abs(X-112):
            flag(X,173,Z+(-2 if Z>120 else 2),red)
        else:flag(X+(-2 if X>112 else 2),173,Z,red,0,1)
    for s in [-1,1]:rotunda(112+s*42,163,120,5,9,red)
    # Garden: enclosed parterres, fountain, flowering canopies
    for k in [-1,1]:
        X=-112+25*k
        box(X-6,164,103,X+6,164,133,brick)
        for j in range(3):
            for side in [-1,1]:
                box(X+side*(6-j*2),165,104+j*2,X+side*(6-j*2),166,132-j*2,bush)
            box(X-6+j*2,165,104+j*2,X+6-j*2,166,104+j*2,leaf)
        for z in (100,135):lamp(X,164,z)
    for x,z in circle(-112,120,37,14):
        if x>-112 and z<120 and abs(x+112+z-120)<14:continue
        box(x,165,z,x,171,z,log)
        for j in range(6):disc(x,170+j,z,5-abs(2-j),azalea if j%3==0 else leaf)
    for r,b in [(8,trim),(7,white),(6,water),(2,white)]:disc(-112,165,96,r,b)
    post(-112,165,96,8)
    # Cut a real ravine under the west stepping stones. Keep both main routes intact.
    for s in (-1,1):
        for x in range(-193,-125):
            for z in range(12,29):
                if x<-189 or x>-130:continue
                if s==-1 and -163<x<-142:continue
                box(x,70,z*s,x,160,z*s,air)
        for i in range(5):
            X=-190+i*12
            for j in range(10):
                disc(X,160-j,19*s,max(0,3.5-j*.36),tuff if j>3 else rock)
        for X in (-191,-129):
            for j in (-5,5):post(X+j,160,s*33,13)
            vault(X,160,s*33,1,0,5,13)
    # Lower ledges along the ravine and hanging gardens below the stepping stones.
    for s in (-1,1):
        for x in range(-188,-130,3):
            for z in [12,28]:
                y=154+rng.randint(-3,2)
                disc(x,y,s*z,rng.randint(2,4),tuff,2)
                disc(x,y+2,s*z,2,moss)
                festoon(x,y+2,s*(z+1 if z==12 else z-1),rng.randint(5,11))
        for j in range(3):
            z=(14+j*6)*s
            for X in (-184,-172,-160,-148,-136):
                disc(X,154+j,z,1.6,rock,2)
                disc(X,156+j,z,1.6,moss)
        for x in [-183,-172,-131]:
            for z in [9,32]:
                shrub(x,160,z*s)
    for X in [-194,-176,-158,-140]:
        for Z in [-198,-108]:shrub(X,184,Z)
    for s in (-1,1):
        for i in range(3):
            X=-168+s*(26+i*6)
            Z=-152+i*13
            post(X,184,Z,10+4*i)
            flag(X,193+4*i,Z+2,navy)



def ascent():
    # The north bridge reaches Y157 here. Fourteen flights rise three blocks each.
    for s in [-1,1]:
        def tile(u,h,v,b):
            put((15+u)*s,h,-70+v,b)
        def local(u,v,j):
            for k in range(j%4):u,v=-v,u
            return u,v
        X,Z=s*15,-70
        square(X,153,Z,6,brick,5)
        square(X,152,Z,6,trim)
        square(X,151,Z,5,gold)
        for r in range(5,0,-1):square(X,145+r,Z,r,white)
        for y in range(158,199):
            square(X,y,Z,6,gold if y%12==0 else brick if y%6==0 else white)
            square(X,y,Z,5,air)
            square(X,y,Z,2,quartz)
            for k in range(4):
                for i in range(-2,3):
                    if y%6 in [1,2,3,4] and y<180:tile(local(i,-6,k)[0],y,local(i,-6,k)[1],sky)
                u,v=local(0,-2,k)
                if y%4==0:tile(u,y,v,light)
        for j in range(15):
            y=157+j*3
            for u in range(-5,-2):
                for v in range(3,6):
                    U,W=local(u,v,j)
                    tile(U,y,W,light if u==-4 and v==4 else gold if v==5 else brick)
                    if j==14:
                        for k in range(1,4):tile(U,y+k,W,air)
                if j==14:continue
                for k in range(5):
                    U,W=local(u,2-k,j)
                    h=y+(k+1)//2
                    tile(U,h,W,trim if u==-3 else white)
                    if k%2==0:tile(U,h+1,W,rail)
                    if j>=12:
                        for a in range(2,6):tile(U,h+a,W,air)
        # Guard the open stairwell on the terrace.
        for u in range(-5,6):
            for v in range(-5,6):
                if v<=-3 or (u<=-3 and v<=-1):
                    if u>=3 and v<=-3:continue
                    if not (v<=-3 and u==2):tile(u,199,v,air)
                else:tile(u,199,v,white)
        for u in range(-5,6):
            for v in [-6,-2]:
                if -2<=u<=2:tile(u,200,v,rail)
        for v in range(-2,6):
            for u in [6]:tile(u,200,v,white)
        for v in range(-5,-2):
            for y in range(199,205):tile(6,y,v,brick if y==199 else air)
        for v in range(2,7):
            for x in range(4,12):
                put(x*s,156,Z+v,brick)
                put(x*s,157,Z+v,white if v!=4 else gold)
                for y in range(158,162):put(x*s,y,Z+v,air)
                if v in (2,6) and 6<=x<=9:put(x*s,158,Z+v,rail)
        for v in [1,7]:lamp(7*s,157,Z+v)


