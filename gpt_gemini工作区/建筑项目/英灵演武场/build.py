"""Aurelia 1.20.1. Coordinates denote floor blocks. Never writes a save."""
import numpy as np, random, math, json, struct, io, zlib
from pathlib import Path
from math import hypot, sin, cos, pi, sqrt, atan2
from nbtlib import File, Compound, List, String, Int, Long, Byte, LongArray
root=Path(__file__).resolve().parent
out=root/'build'
out.mkdir(exist_ok=True)
rng=random.Random(1729)
V=np.zeros((288,560,544),np.uint8)
palette=[]
def block(s):
    palette.append(s)
    return len(palette)-1
air,rock,andes,tuff,slate,dark,grass,moss,dirt,white,ivory,brick,trim,base,blue,navy,gold,light,cyan,glass,water,leaf,tree,log,fl,rose,sand,red,green,teal,purple,wood,rail,ice,step=map(block,(
'air stone andesite tuff deepslate deepslate_bricks grass_block moss_block dirt smooth_quartz calcite quartz_bricks polished_diorite polished_blackstone_bricks blue_concrete lapis_block gold_block sea_lantern diamond_block cyan_stained_glass water oak_leaves[persistent=true] spruce_leaves[persistent=true] spruce_log oxeye_daisy poppy smooth_sandstone red_concrete lime_concrete cyan_concrete purple_concrete spruce_planks quartz_slab packed_ice smooth_quartz_stairs[facing=south]').split())
def put(x,y,z,b): V[y,z+336,x+272]=b
def box(x,y,z,X,Y,Z,b): V[y:Y+1,z+336:Z+337,x+272:X+273]=b
def disc(x,y,z,r,b,h=1,inner=-1):
    for k in range(-int(r),int(r)+1):
        w=int(sqrt(r*r-k*k))
        if abs(k)>inner: box(x-w,y,z+k,x+w,y+h-1,z+k,b)
        else:
            j=int(sqrt(inner**2-k*k))+1
            box(x-w,y,z+k,x-j,y+h-1,z+k,b)
            box(x+j,y,z+k,x+w,y+h-1,z+k,b)
def circle(x,z,r,n):
    return [(x+round(r*cos(i*2*pi/n)),z+round(r*sin(i*2*pi/n))) for i in range(n)]
def island(x,y,z,a,b,p=2,depth=50):
    # Layered cliffs and irregular buttresses under an uninterrupted build plate.
    for u in range(-a-4,a+5):
        for v in range(-b-4,b+5):
            r=((abs(u)/a)**p+(abs(v)/b)**p)**(1/p)
            X,Z=x+u,z+v
            q=sin(X*.35+cos(Z*.23))+sin(Z*.41)+cos((X-Z)*.18)
            if r>1+max(0,q*1.35)/min(a,b):continue
            d=int(max(4,depth*(1-min(r,1)**1.45)**.72 +q*depth*.108+sin(atan2(v,u)*9)*r*depth*.16+rng.random()*2))
            low=y-d
            box(X,low,Z,X,y-3,Z,rng.choice([rock,rock,andes,tuff]))
            box(X,low,Z,X,low+d//3,Z,rng.choice([slate,slate,andes,tuff]))
            box(X,y-2,Z,X,y-1,Z,dirt)
            put(X,y,Z,grass if rng.random()<.84 else moss)
            if r>.965 and rng.random()<.22:put(X,y+1,Z,rng.choice([leaf,moss,andes]))
isles=[(0,160,0,56,56,2,61),(0,152,-192,96,96,2,68),
(152,160,0,48,88,8,52),(-152,160,0,56,44,6,46),
(-168,184,-152,48,60,5,48),(-112,164,120,48,48,2,47),(112,156,120,48,48,2,49)]
for args in isles:island(*args)
satellites=[(-64,141,69,8),(68,133,62,7),(92,176,-103,8),(-95,163,-75,7),(133,143,-184,13),(-229,171,-65,9),(26,139,107,8),(209,130,83,10),(-183,141,84,12),(-112,152,-234,9),(78,161,164,6)]
for x,y,z,a in satellites:
    island(x,y,z,a,a,2,a*2)
def spire(x,y,z,h=11):
    box(x,y+1,z,x,y+h-2,z,log)
    for i in range(2,h+1):
        disc(x,y+i,z,2.15 if i<h*.62 else 1.5 if i<h-1 else .6,tree,inner=0 if i<=h-2 else -1)
def lamp(x,y,z):
    for i,b in enumerate([dark,white,gold,light,rail],1):put(x,y+i,z,b)
def bed(x,y,z):
    disc(x,y,z,3.55,trim)
    disc(x,y,z,2.6,moss)
    for X,Z in circle(x,z,2,12):put(X,y+1,Z,rng.choice([rose,fl,leaf,leaf]))
    spire(x,y,z,rng.randint(9,15))
def pillar(x,y,z,h):
    for i,b,r in [(1,base,1),(2,dark,1),(3,gold,1),(4,trim,1),(h-2,trim,1),(h-1,gold,1),(h,white,1)]:
        box(x-r,y+i,z-r,x+r,y+i,z+r,b)
    box(x,y+5,z,x,y+h-3,z,white)
    for X,Z in circle(x,z,1,4):box(X,y+5,Z,X,y+h-3,Z,brick)
    for X,Z in circle(x,z,1,4):put(X,y+2,Z,light)
def dome(x,y,z,r):
    disc(x,y,z,r+1,white,1,r-2)
    disc(x,y+1,z,r,gold,1,r-2)
    for j in range(r+1):
        w=sqrt(r*r-j*j)
        disc(x,y+j+2,z,w,navy,1,w-1.6)
        for X,Z in circle(x,z,w,8):put(X,y+j+2,Z,gold)
    box(x,y+r+3,z,x,y+r+5,z,gold)
    put(x,y+r+4,z,light)
def arch(x,y,z,dx,dz,w,h):
    for k in range(-w,w+1):
        X,Z=x+k*dx,z+k*dz
        bottom=h-int(w-sqrt(max(0,w*w-k*k)))
        box(X-dz,y+bottom,Z-dx,X+dz,y+h+1,Z+dx,white)
        put(X,y+h+2,Z,gold)
        if k==0: put(X,y+bottom,Z,light)
def pavilion(x,y,z,r=6,h=11):
    disc(x,y,z,r+2,trim)
    disc(x,y,z,r+1,brick)
    for X,Z in circle(x,z,r,8):pillar(X,y,Z,h)
    dome(x,y+h,z,r+1)
def flag(x,y,z,b,dx=1,dz=0):
    for i in range(-2,3):
        for j in range(11-abs(i)):
            put(x+dx*i,y-j,z+dz*i,gold if j==0 or j==10-abs(i) or abs(i)+abs(j-4)==2 else b)
# Outer campuses: reserve flat floors, border gardens and recognisable entrance markers.
for x,y,z,r,b in [(0,152,-192,80,sand),(112,156,120,33,sand),(-112,164,120,22,brick)]:
    disc(x,y,z,r,b)
    for u in ([25,50,75] if x==0 else [r-3]):
        disc(x,y,z,u,gold if u%2==0 else white,1,u-1.15)
    disc(x,y,z,r+2,dark,1,r)
    for X,Z in circle(x,z,r+8,24):
        if abs(X-x)>10 and abs(Z-z)>10 and abs(abs(X-x)-abs(Z-z))>9:bed(X,y,Z)
# Northern broken arcade
for i in [-3,-2,0,1,3]:
    X=i*12
    Z=-273
    for j in [-6,6]:pillar(X+j,152,Z,19)
    arch(X,152,Z,1,0,6,19)
    if i in (-3,0,3):
        for j in [-6,6]:pillar(X+j,173,Z,13)
        arch(X,173,Z,1,0,6,13)
for s in [-1,1]:
    pavilion(69*s,152,-142)
    pavilion(112+s*37,156,120,5)
    flag(112+s*37,167,114,red)
    for i in range(4 if s==1 else 0):
        x=119+i*22
        box(x-8,160,-73,x+8,160,28,moss)
        box(x-9,160,-74,x-9,160,29,brick)
        for k in [25,50,75,100]:box(x-8,160,28-k,x+8,160,28-k,white)
        box(x-3,161,-74,x+3,167,-74,white)
        box(x-2,162,-74,x+2,166,-74,red)
        put(x,164,-74,white)
    for i in range(-3,4):bed(152+s*42,160,i*20)
for x,z,y in [(152,54,160),(-112,144,164),(-152,23,160),(-168,-179,184)]:pavilion(x,y,z)
for i in range(8):
    for j in range(8):
        x,z=-124+i*3,108+j*3
        box(x,164,z,x+2,164,z+2,base if (i+j)%2 else white)
for i in range(5):
    X=-190+i*12
    for j in (-1,1):
        z=j*19
        box(X-2,161,z-2,X+2,162+i*2,z+2,brick)
        box(X-2,163+i*2,z-2,X+2,163+i*2,z+2,navy if j==1 else gold)
for i in range(4):
    x,y,z=-194+i*18,201+i*6,-131-i*9
    for k in range(120):
        a=k*pi/60
        for r in [8,9]:put(x,y+round(r*cos(a)),z+round(r*sin(a)),gold if k%15 else light)

# Frame the approach to each island with a low terrace instead of a sheer dirt edge.
for x,y,z,a in satellites:
    bed(x,y,z)
    if a>9: arch(x,y,z+5,1,0,4,10)
    if a>9:
        for X in (x-4,x+4):pillar(X,y,z+5,10)
for x,y,z,r in [(0,160,0,56),(112,156,120,48),(-112,164,120,48),(0,152,-192,96)]:
    for i in range(r*7):
        a=i*2*pi/(r*7)
        X,Z=x+round(r*cos(a)),z+round(r*sin(a))
        if i%37<8 and abs(X-x)>8 and abs(Z-z)>9:
            for j in range(1,3+int(4*(1+sin(i*.31)))):
                put(X+round(2*cos(a)),y-j,Z+round(2*sin(a)),leaf)
            box(min(X,X+round(2*cos(a))),y-1,min(Z,Z+round(2*sin(a))),max(X,X+round(2*cos(a))),y-1,max(Z,Z+round(2*sin(a))),leaf)
# Main island, concentric terrazzo and compass
for r,b in [(54,dark),(53,trim),(51,gold),(50,brick),(44,white),(40,navy),(39,gold),(38,white),(32,trim),(31,brick),(27,navy),(26,white)]:
    disc(0,160,0,r,b)
for x in range(-38,39):
    for z in range(-38,39):
        r=hypot(x,z)
        if r>38:continue
        a=atan2(z,x)
        n=round(a*4/pi)
        d=a-n*pi/4
        if abs(sin(d))*r<.19*((36 if n%2==0 else 29)-r):
            put(x,160,z,gold if d>=0 else navy)
        if 30<r<32 and abs(sin(16*a))<.24:put(x,160,z,light)
# Bridges with arched spandrels, graded deck and raised edges.
def bridge(x,z,y,X,Z,Y,w,lo,hi):
    L=hypot(X-x,Z-z)
    u,v=(X-x)/L,(Z-z)/L
    for i in range(min(x,X)-w,max(x,X)+w+1):
        for j in range(min(z,Z)-w,max(z,Z)+w+1):
            t=(i-x)*u+(j-z)*v
            s=abs((i-x)*v-(j-z)*u)
            if not lo<=t<=L-hi or s>w+.49:continue
            h=y+round((Y-y)*max(0,min(1,(t-lo)/(L-lo-hi))))
            a=abs(((t-lo)%22)-11)/11
            depth=2+round(9*(1-sqrt(max(0,1-a*a))))
            box(i,h-depth,j,i,h-1,j,trim if s<w-1 else white)
            box(i,h+1,j,i,max(y,Y)+5,j,air)
            edge=s>w-.68
            put(i,h,j,navy if s<.6 else gold if abs(s-w+1)<.45 else brick)
            if s<w-1 and y!=Y:
                # Half-step on the lower side of each grade transition.
                ahead=t+(1 if Y>y else -1)*max(abs(u),abs(v))
                if y+round((Y-y)*max(0,min(1,(ahead-lo)/(L-lo-hi))))>h:put(i,h+1,j,rail)
            if edge:
                put(i,h-1,j,gold)
                if a>.85:
                    box(i,h-13,j,i,h-3,j,white)
                    put(i,h-12,j,navy)
                    put(i,h-13,j,gold)
                put(i,h+1,j,white)
                put(i,h+2,j,rail)
            if s<.55 and round(t)%10==0:put(i,h,j,light)
    for t in range(lo+6,int(L-hi)-4,17):
        for b in (-w,w):lamp(round(x+t*u-v*b),y+round((Y-y)*(t-lo)/(L-lo-hi)),round(z+t*v+u*b))
roads=[(0,0,160,0,-192,152,5,45,86),(0,0,160,152,0,160,4,41,34),
(0,0,160,-152,0,160,4,41,34),(0,0,160,-112,120,164,4,42,32),
(0,0,160,112,120,156,4,42,29),(-152,0,160,-168,-152,184,4,26,39),
(-168,-152,184,0,-192,152,4,32,79)]
for road in roads:bridge(*road)
# Main gate, three vaulted bays and two side passages.
for x in (-18,-8,8,18):
    for z in (36,48):pillar(x,160,z,20)
    arch(x,160,42,0,1,6,20)
for z in (36,48):
    for x,w in [(-13,5),(0,8),(13,5)]:arch(x,160,z,1,0,w,20)
    for x in (-13,13):flag(x,178,z-2,blue)
for s in (-1,1):
    box(10*s-8,181,36,10*s+8,181,48,brick)
    dome(s*14,181,42,5)
box(-7,181,36,7,181,48,brick)
dome(0,182,42,10)
box(-6,160,34,6,160,51,trim)
for x in [-6,6]:box(x,160,34,x,160,51,gold)
box(-2,160,34,2,160,50,navy)
# Side galleries in four wings. Keep the east/west thoroughfare open.
for s in (-1,1):
    for t in (-1,1):
        x,z=s*39,t*17
        box(x-6,160,z-10,x+6,160,z+10,trim)
        box(x-5,161,z-9,x+5,174,z+9,air)
        for X in (x-5,x+5):
            for k in (-10,0,10):pillar(X,160,z+k,14)
            for k in [-5,5]:arch(X,160,z+k,0,1,5,14)
        for k in [-10,10]:arch(x,160,z+k,1,0,5,14)
        box(x-5,175,z-10,x+5,175,z+10,brick)
        for k in [-5,5]:
            dome(x,175,z+k,5)
            b=[red,teal,purple,green][(t+1)+(k>0)] if s<0 else navy
            flag(x+s*3,173,z+k,b,0,1)
            disc(x,161,z+k,2.4,base)
            disc(x,162,z+k,1.6,gold)
            put(x,163,z+k,light)
            box(x-3,160,z+k-3,x+3,160,z+k+3,b)
        for k in (-1,1):lamp(x-s*8,160,z+k*7)
    pavilion(21*s,160,-39,6,13)
    for X,Z in [(26,39),(47,8),(47,-9),(27,-29),(11,-46),(28,15),(24,-20)]:
        bed(s*X,160,Z)
    for z in (-5,5):lamp(s*32,160,z)
    for z in (-31,28):lamp(s*9,160,z)
# Contained stepped fountain with glazed core
disc(0,160,0,11,trim)
disc(0,160,0,10,light)
disc(0,161,0,11,white)
disc(0,161,0,10,water)
disc(0,161,0,4,navy,2)
disc(0,163,0,4,gold)
disc(0,164,0,3,light)
for y in range(-7,8):
    r=round((7-abs(y))*.75)
    for x in range(-r,r+1):
        for z in range(-r,r+1):
            d=abs(x)+abs(z)
            if d<=r:put(x,174+y,z,light if d<r or r==0 else cyan if x*z==0 or y==0 else glass)
for x in (-10,10):
    for z in (-10,10):
        for j,b,r in [(1,base,2),(2,dark,2),(3,gold,2),(4,trim,2),(16,gold,1),(17,white,1)]:
            box(x-r,160+j,z-r,x+r,160+j,z+r,b)
        box(x-1,165,z-1,x+1,175,z+1,white)
        for X,Z in circle(x,z,1,4):box(X,165,Z,X,175,Z,brick)
        box(x,178,z,x,180,z,gold)
        put(x,179,z,light)
# Guard rails on plaza rim, with generous gaps at roads
for x in range(-54,55):
    for z in range(-54,55):
        if 52<hypot(x,z)<=53.4 and abs(z)>7 and abs(x)>8 and (z<0 or abs(abs(x)-z)>13) and not(z>0 and abs(x)<20):
            put(x,161,z,white)
            put(x,162,z,rail)
# Suspended ice cascades with enclosed tips to prevent void fluid updates
for x,y,z in [(53,160,15),(-53,160,15),(-22,152,-99),(22,152,-99),(134,156,162),(-134,164,162)]:
    for i in range(-1,2):
        box(x+i,y-34+abs(i)*9,z,x+i,y,z,ice)
        put(x+i,y,z,glass)
# Garden paths and viewing benches, terrace front lawns, outer landing aprons
for x,y,z in [(-112,164,120),(112,156,120)]:
    disc(x,y,z,40,trim,1,38)
    for s in [-1,1]:
        for j in range(3):
            box(x-13,y+1+j,z+s*(34+j),x+13,y+1+j,z+s*(34+j),brick)
            box(x-13,y,z+s*(34+j),x+13,y+j,z+s*(34+j),trim)
for x in [-184,-119]:
    for z in [-31,32]:bed(x,160,z)
for x in [-202,-134]:
    for z in [-117,-183]:bed(x,184,z)
for i in [-1,1]:
    for j in range(5):
        x=152+i*(j*7+6)
        box(x-3,160,34,x+3,160,36,brick)
        box(x-3,160,37,x+3,160,37,gold)
for x,z in [(144,34),(160,34),(112,34),(192,34)]:lamp(x,160,z)
from finish import detail
detail(globals())
print('blocks',np.count_nonzero(V),flush=True)
np.save(out/'blocks.npy',V)
def state(s):
    name,_,data=s.partition('[')
    c=Compound(Name=String('minecraft:'+name))
    if data:c['Properties']=Compound({k:String(v) for k,v in [p.split('=') for p in data[:-1].split(',')]})
    return c
def chunk(x,z,a):
    sections=[]
    for y in range(18):
        v=a[y*16:y*16+16]
        if not v.any():continue
        ids,ix=np.unique(v,return_inverse=True)
        bs=Compound(palette=List[Compound]([state(palette[i]) for i in ids]))
        if len(ids)>1:
            bits=max(4,(len(ids)-1).bit_length())
            n=64//bits
            ix=np.pad(ix.flatten(),(0,-4096%n)).astype(np.uint64).reshape(-1,n)
            bs['data']=LongArray((ix << (np.arange(n,dtype=np.uint64)*bits)).sum(axis=1).view('i8'))
        sections.append(Compound(Y=Byte(y+4),block_states=bs,biomes=Compound(palette=List[String]([String('minecraft:the_void')]))))
    f=File(dict(DataVersion=Int(3465),xPos=Int(x),yPos=Int(0),zPos=Int(z),Status=String('minecraft:full'),
        LastUpdate=Long(0),InhabitedTime=Long(0),isLightOn=Byte(0),sections=List[Compound](sections),
        structures=Compound(starts=Compound(),References=Compound()),block_entities=List[Compound](),fluid_ticks=List[Compound](),block_ticks=List[Compound]()))
    buf=io.BytesIO()
    f.write(buf)
    return zlib.compress(buf.getvalue())
region=out/'dimensions/aurelia/training_ground/region'
region.mkdir(exist_ok=True,parents=True)
files={}
count=0
for x in range(-17,17):
    for z in range(-21,14):
        a=V[:,336+z*16:352+z*16,272+x*16:288+x*16]
        if not a.any():continue
        data=chunk(x,z,a)
        buf=files.setdefault((x//32,z//32),bytearray(8192))
        i=(x%32+32*(z%32))*4
        buf[i:i+4]=struct.pack('>I',len(buf)//4096*256+(len(data)+4100)//4096)
        buf.extend(struct.pack('>IB',len(data)+1,2)+data)
        buf.extend(bytes(-len(buf)%4096))
        count+=1
for (x,z),buf in files.items():(region/f'r.{x}.{z}.mca').write_bytes(buf)
print(count,'chunks',len(files),'regions')
(out/'palette.json').write_text(json.dumps(palette))


