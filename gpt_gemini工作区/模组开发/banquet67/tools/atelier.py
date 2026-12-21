"""Rebuild Banquet 67 voxel meshes, animation tracks, atlases and orthographic proofs."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import numpy as np
import json, math, itertools
root=Path(__file__).resolve().parents[1]
res=root/'src/main/resources/assets/banquet67'
def dump(path,data):
    (res/path).write_text(json.dumps(data,separators=(',',':'))+'\n')
colors='14101f 272034 433449 701129 ad1639 e9354d ff7881 7e4426 c67b37 f5bb50 fff2a6 fff2cf c6b9b0 778498 29214f 53359c 9753f5 e38aff ff1573 ffc2e4 145980 2dacc4 72f4ff f6ffff 59201a 9d4531 f59256 fbdc86 4f1024 120d16 c5d6e9 56316d'.split()
rgb=np.array([list(bytes.fromhex(c)) for c in colors])
atlas=Image.new('RGB',(128,128))
for i,c in enumerate(rgb):
    for y,x in itertools.product(range(16), repeat=2):
        v=(1.15-y*.019)+(.16 if y in (1,4) and i in (8,9,10,12,13,30) else 0)
        v+=.025*((x*3+y*7)%5-2)
        if min(x,y,15-x,15-y)==0:v*=.84
        atlas.putpixel((i%8*16+x,i//8*16+y),tuple(np.clip(c*v,0,255).astype(int)))
atlas.save(res/'textures/entity/regalia.png')
mask=Image.new('RGBA',atlas.size)
for c in [10,17,18,19]:
    x,y=c%8*16,c//8*16
    mask.paste(atlas.crop((x,y,x+16,y+16)),(x,y))
mask.save(res/'textures/entity/regalia_glowmask.png')
atlas.save(res/'textures/item/regalia.png')
faces='north south east west up down'.split()
def bone(n,p=(0,0,0),parent='root'):
    global current
    current=n
    bones[n]=dict(name=n,pivot=list(p),cubes=[])
    if parent:bones[n]['parent']=parent
def start():
    global bones,parts
    bones={};parts=[]
    bone('root',parent=None)
def box(x,y,z,w,h,d,c,rz=0,ry=0,rx=0):
    # Coordinates use the centre, Y up, front at negative Z.
    o=[round(a-b/2,4) for a,b in zip((x,y,z),(w,h,d))]
    u=[16*(c%8),16*(c//8)]
    q=dict(origin=o,size=[w,h,d],uv={f:dict(uv=u,uv_size=[16,16]) for f in faces})
    if any((rx,ry,rz)):q.update(rotation=[rx,ry,rz],pivot=[x,y,z])
    bones[current]['cubes'].append(q)
    parts.append(((x,y,z),(w,h,d),c,(rx,ry,rz)))
def digit(x,y,z,k,back=False):
    for j,row in enumerate(['1110111','1000001','1110010','1010010','1110010']):
        for i,v in enumerate(row):
            if v=='1':box(x+(i-3)*k*(-1 if back else 1),y+(2-j)*k,z,k*1.01,k*1.01,.16,10)
def geo(name):
    dump('geo/entity/'+name+'.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=dict(identifier='geometry.banquet67.'+name,texture_width=128,texture_height=128,visible_bounds_width=5,visible_bounds_height=5,visible_bounds_offset=[0,1.2,0]),bones=list(bones.values()))]})
    proofs[name]=parts.copy()
proofs={}
def guest(role):
    start()
    host=role=='marshal'; echo=role=='echo'
    cloth,trim,accent=(4,9,5) if host else (14,16,17) if echo else (0,9,18)
    bone('body',(0,12,0))
    box(0,18,0,8,11,4.6,cloth)
    box(0,17,-2.38,4.7,9,.32,28 if host else 2)
    box(0,21,-2.65,3,4,.3,11)
    for side in [-1,1]:
        box(side*2.25,20,-2.85,1.55,6,.5,trim,-side*24)
        box(side*2.25,20,-3.14,1,5.8,.25,1,-side*24)
        box(side*.87,22,-3.6,1.45,1.1,.65,accent,side*17)
        for j in range(3):box(side*1.1,14.9+j*1.35,-2.8,.54,.55,.35,trim,45)
    box(0,22,-4,.9,.9,.7,10,45)
    box(0,13.5,0,8.4,1.25,4.95,0)
    box(0,13.5,-2.62,2.3,1.3,.4,trim)
    box(0,13.5,-2.9,1,.85,.3,accent,45)
    box(0,19,2.4,6,7,.3,0)
    digit(0,19,2.68,.68,True)
    bone('head',(0,23,0),'body')
    box(0,26.45,0,7.6,7.1,6.85,29)
    if host:
        for side in [-1,1]:
            box(side*1.86,26.45,-3.5,3.72,6.6,.7,11 if side<0 else 3)
            box(side*1.8,27.2,-3.98,2.45,1.1,.48,0,side*17)
            box(side*1.8,27.1,-4.25,.55,1,.2,18 if side<0 else 10,45)
            box(side*2.44,25.55,-4,.7,.68,.28,5 if side<0 else 9,45)
            box(side*2,24.95,-4.1,1.6,.48,.2,0,side*31)
            box(side*4,28,0,1.3,4.8,5,4,side*17)
            box(side*4.2,25,-.8,.75,1.55,.75,9,45)
        box(0,24.55,-4,3.3,.9,.3,0)
        for i in range(-2,3):box(i*.57,24.6,-4.2,.44,.47,.12,10)
        box(0,30,0,8,1.5,7,3)
        for i in range(-2,3):box(i*1.6,30.9+(i%2)*.4,0,1.9,2.5,5.4,5,i*13)
        box(-2,32,0,6,.6,5,0,13)
        box(-2.25,33.45,0,4.2,2.9,4.1,1,13)
        box(-2.1,32.7,0,4.4,.6,4.25,9,13)
        box(-2.7,35,0,4.6,.4,4.4,9,13)
    else:
        box(0,25.5,-3.5,6.6,4.6,.7,1)
        for side in [-1,1]:
            box(side*1.75,26.7,-4,2.45,.68,.35,10 if echo else 18,side*14)
            box(side*3.5,25.3,-3.6,.55,3,.45,trim,-side*15)
        box(0,24.6,-4,1.35,1.35,.3,trim,45)
        box(0,28.9,0,12,.62,10,trim,-6)
        box(0,29.4,0,12.2,.7,10.2,cloth,-6)
        box(.28,31.5,0,7.8,4.25,7,cloth,-6)
        box(.2,30.35,0,8,1.2,7.25,accent,-6)
        box(.4,33.68,0,7.4,.42,6.6,trim,-6)
        box(3,30.2,-3.9,1.8,1.8,.6,trim,45)
        for i in range(3):box(4.1+i*.55,32+i*.7,-3.65,.95,3.7-i*.35,.45,accent if i!=1 else trim,-26-i*9)
        if echo:
            for i in [-1,1]:
                box(i*5,31,1,1.5,8,1.6,16,-i*30)
                box(i*6.8,34,1,1.2,2,1.4,17,-i*30)
                box(i*5,24,1,4.5,1.4,3.8,15,i*26)
                box(i*6.7,24,1,2,2,2,17,45)
                for j in range(3):box(i*(6.5+j*.85),19-j*2,2,.7,1.6,.7,16,45)
    for side,suffix in [(-1,'L'),(1,'R')]:
        bone('tail'+suffix,(side*2,14,2),'body')
        box(side*2.65,9.6,2.9,3.6,9,.75,cloth,side*9,0,-8)
        box(side*3.3,5.25,3.55,3.7,.7,.9,trim,side*9)
        if host:
            for i in range(2):
                for j in range(4):box(side*(1.8+i*1.5+.22*j),12-j*1.6,2.27+.23*j,1.45,1.6,.2,11 if (i+j)%2 else 0,side*8)
        bone('leg'+suffix,(side*2,13,0))
        box(side*2,7.45,0,3.45,10.9,3.6,1 if not echo else 14)
        box(side*3.7,7.6,0,.24,10,.8,trim)
        box(side*2,1.5,-.85,3.8,2.9,5.6,29)
        box(side*2,.35,-.85,3.9,.68,5.7,trim)
        box(side*2,2.3,-3.7,2.2,.66,.22,trim)
        bone('arm'+suffix,(side*5.6,22,0),'body')
        box(side*5.9,19.75,0,3.25,5.7,4,cloth)
        box(side*5.9,22.55,0,4.15,1.1,4.6,trim)
        for t in [-1,0,1]:box(side*7.85,21.1,t*1.28,.44,2,.52,10 if not echo else 17)
        bone('wrist'+suffix,(side*5.9,17,0),'arm'+suffix)
        box(side*5.9,15.5,0,3.05,3.6,3.7,cloth)
        box(side*5.9,14,0,3.4,1.1,4,trim)
        box(side*5.9,11.9,0,3.1,3.1,3.45,23)
        box(side*4.34,12,-.94,1,1.8,1.5,11)
        if host and side==1:
            box(6,11.8,-2.2,.92,1,5,8)
            box(6,11.8,-4.6,1,3,.66,9)
            box(6,12,-7.9,.65,2,6.1,30)
            box(6,11.2,-8,.75,.42,6.5,10)
        if host and side<0:
            bone('cards',(-8,19,0),'body')
            for i in range(3):
                x=-9-i*1.35;y=15+i*3.7
                box(x,y,0,3.25,2.15,.32,9,22-i*21)
                box(x,y,-.25,2.9,1.8,.23,0,22-i*21)
                box(x,y,-.47,.85,.85,.26,5,45)
    geo(role)
for role in ('marshal','maestro','echo'):guest(role)

def relic(stage):
    start()
    for y,w,h,c in [(1,5,1,8),(2,8,1,9),(3,5,1,1),(4,3,2,10),(5,6,1,9),(6,10,1,8),(7,14,1,9),(8,16,1,10),(8.7,14,.5,0)]:
        box(0,y,0,w,h,w,c,ry=45 if y<6 else 0)
    bone('gem',(0,13,0))
    box(0,13,0,5,5,5,18 if stage<3 else 5,45,45)
    box(0,13,0,4,6,4,19,45,-45)
    bone('lid',(0,16,0))
    for i in range(12):
        t=i*math.pi/6
        if stage>=2 and i in ([0,1,5,8] if stage==2 else [0,1,2,4,5,7,8,10,11]):continue
        for y,r,w,h,c in [(10,7,3.6,1,9),(12,6.5,3.1,3,13),(14,6.1,3,1,30),(15.5,5.3,2.7,2,12),(16.8,4,2,1,9)]:
            if y==12 and i%3==0:continue
            if stage and i in (2,3,6,9,11) and y==14:c=18
            box(r*math.sin(t),y,-r*math.cos(t),w,h,1.1,c,ry=-30*i)
    box(0,17.9,0,7,1.2,7,9)
    box(0,19,0,3,1.3,3,10)
    bone('crown',(0,23,0))
    box(0,22.7,0,8,6,2,8)
    box(0,22.7,-.1,7.4,5.35,2.2,28)
    digit(0,22.7,-1.31,.88)
    digit(0,22.7,1.16,.88,True)
    for i in [-1,0,1]:box(i*3,26+(i==0)*.7,0,1.85,1.85,1.85,9,45)
    bone('orbit',(0,13,0))
    for i in [-1,1]:
        box(i*9,12,0,.68,8,.8,8)
        box(i*9,9,0,1.15,4,1,9)
        if i<0:
            for j in [-1,0,1]:box(i*9+j*.76,17,0,.46,4,.58,10)
            box(i*9,15,0,2,1,.72,9)
        else:box(i*9,17,0,1.72,6,.8,30)
    geo('relic'+str(stage))
for i in range(4):relic(i)
def track(seq,d):
    return {str(round(i*d/(len(seq)-1),3)):v for i,v in enumerate(seq)}
def anim(name,d,loop=True,**kw):
    frames={}
    for key,seq in kw.items():
        n,_,typ=key.partition('_')
        frames.setdefault(n,{})[typ or 'rotation']=track(seq,d)
    animations[name]=dict(loop=loop,animation_length=d,bones=frames)
def spin(v):return [[0,v*k/4,0] for k in range(5)]
def r(*xs):return [[x,0,0] for x in xs]
def vert(*ys):return [[0,y,0] for y in ys]
def saveanim(key):
    dump('animations/entity/'+key+'.animation.json',dict(format_version='1.8.0',animations=animations))
for role in ('marshal','echo','maestro'):
    animations={}
    h=role=='marshal'
    for name,d,torso,head,left,right,bend,lift in [
        ('summon',1.9,[30,-8,0],[26,-18,0],[5,111,14],[5,111,15],[0,32,0],[-12,1,0]),
        ('welcome',3.9,[0,38,36,0,0],[0,16,-8,-15,0],[12,35,33,75,12],[18,63,68,35,15],[0,54,54,16,0],[0,-1,-1,0,0]),
        ('idle',2.4,[1,-2,1],[4,-3,4],[10,15,10],[16,12,16],[6,14,6],[0,.32,0]),
        ('conduct',1.5,[0,-9,8,0],[1,-14,8,1],[16,142,67,16],[18,38,122,18],[5,28,4,5],[0,.42,0,0]),
        ('serve',.55,[0,-12,18,0],[1,10,-5,1],[12,50,18,12],[40,151,90,40],[25,52,0,25],[0,.5,0,0]),
        ('laugh',1.5,[-5,-14,-6,-15,-5],[-12,-34,-17,-33,-12],[22,48,35,48,22],[35,65,49,65,35],[28,49,32,49,28],[0,.5,0,.5,0]),
        ('core_hurt',.6,[0,-23,9,0],[0,-29,6,0],[15,67,19,15],[12,74,15,12],[0,55,25,0],[0,0,-.5,0]),
        ('finisher_charge',3,[0,12,-13,-18],[0,16,-29,-24],[15,45,122,149],[12,45,122,149],[0,57,32,10],[0,-1,1,2]),
        ('finisher_cast',2.2,[-18,20,14,0],[-25,16,-9,0],[150,76,60,10],[150,76,60,10],[0,9,26,0],[2,-1,0,0]),
        ('collapse',.8,[0,14,35],[0,15,32],[14,65,0],[19,54,0],[16,0,0],[0,1,-7]),
        ('blink',.35,[0,15,0],[0,12,0],[0,75,0],[0,64,0],[0,45,0],[0,1,0])]:
        loop=name=='idle'
        a=1 if h else -1
        def spread(v):return round(float(36*np.sin(np.radians(v*2))),2)
        k=dict(body=r(*[-x for x in torso]),head=[[-v,a*v*.65,0] for v in head],root_position=vert(*lift),
               armL=[[v,0,-spread(v)] for v in left],armR=[[v,0,spread(v)] for v in right],
               wristR=r(*[x for x in bend]),wristL=r(*[x*.6 for x in bend]),
               tailL=r(*[-x*.6 for x in torso]),tailR=r(*[-x*.8 for x in torso]))
        if role=='echo' and name=='blink':k['root'] = spin(360)
        if role=='echo' and name=='serve': k['armR']=[[48,0,28],[128,0,-36],[92,0,1],[26,0,8]]
        if h:k['cards']=[[0,-15,4],[0,15,-6],[0,-15,4]]
        elif name in ('welcome','conduct','blink'):
            k.update(legL=r(0,-23,5,0),legR=r(0,19,-9,0),root_position=[[0,0,0],[3,0,1],[-2,0,-1],[0,0,0]])
        if name in ('blink','collapse','summon'):
            k['root_scale']={'blink':[[1]*3,[.2,1.35,.2],[1]*3],'collapse':[[1]*3,[1.05]*3,[.04]*3],'summon':[[.1]*3,[1.08]*3,[1]*3]}[name]
        anim(name,d,loop,**k)
    saveanim(role)
animations={}
for i in range(4):
    anim('pulse'+str(i),4-i*.8,orbit=spin(360),lid=spin(-360),gem=spin(720),
         crown_position=vert(0,1,0),crown=[[0,-24,0],[0,24,0],[0,-24,0]],
         gem_scale=[[1]*3,[1.16+.1*i]*3,[1]*3],lid_position=vert(0,.7+i*.6,0))
saveanim('relic')
def item(name):
    proofs[name]=parts.copy()
    elements=[]
    for (x,y,z),size,c,rot in parts:
        u,v=2*(c%8),2*(c//8)
        el={'from':[round(a-b/2,3) for a,b in zip((x,y,z),size)],'to':[round(a+b/2,3) for a,b in zip((x,y,z),size)],
            'faces':{f:dict(texture='#skin',uv=[u,v,u+2,v+2]) for f in faces}}
        for axis,deg in zip('xyz',rot):
            if deg:el['rotation']=dict(origin=[x,y,z],axis=axis,angle=deg)
        elements.append(el)
    tex='banquet67:item/'
    display={}
    for side in ('left','right'):
        display['firstperson_'+side+'hand']=dict(rotation=[12,25,0],translation=[1,2,0],scale=[.62]*3)
        display['thirdperson_'+side+'hand']=dict(rotation=[12,0,0],translation=[0,3,1],scale=[.58]*3)
    display['ground']=dict(rotation=[12,0,0],translation=[0,2,0],scale=[.56]*3)
    display['fixed']=dict(rotation=[0,180,0],scale=[.85]*3)
    dump('models/item/'+name+'_held.json',dict(textures=dict(skin=tex+'regalia',particle=tex+name),elements=elements,display=display))
    dump('models/item/'+name+'.json',dict(loader='forge:separate_transforms',gui_light='front',textures=dict(particle=tex+name),
         base=dict(parent=tex+name+'_held'),perspectives=dict(gui=dict(parent='minecraft:item/generated',textures=dict(layer0=tex+name)))))
start()
for y,w,h,c in [(3,6,1,8),(4,8,1,11),(5.4,10,1.8,30),(6.6,12,.8,3),(7.45,13,1,9),(8.1,12,.4,24)]:box(8,y,8,w,h,w,c)
digit(8,5.5,2.78,.32)
for i in range(7):
    box(8,8.6+(i%3)*.25,4+i*1.26,9-i%3,.65,.73,27 if i%2 else 26,ry=22.5 if i%2 else -22.5)
for x,z in [(5,6),(9,10),(11,6)]:
    box(x,9.48,z,2.6,1.1,2.7,4,ry=45)
    box(x,10.08,z,2,.23,2,6,ry=45)
    box(x,10.22,z,.6,.18,.6,11)
for i in range(3):box(5+i*2.65,9.6,8,.57,.44,7,24,ry=-22.5)
for x in [10.5,12]:box(x,12.2,11,.47,8,.47,8,-22.5)
item('chocolate_sausage_noodles')
start()
for y,w,h,c in [(2,5,1,13),(3,6,1,30),(7,6,7,23),(11,5,1,30),(12.2,3.5,1.6,23),(13.5,4.4,.9,9),(14.4,4.3,.9,5)]:
    box(8,y,8,w,h,w,c)
box(8,7,8,6.25,4,6.25,20)
digit(8,7,4.75,.65)
box(5.45,8.6,4.75,.42,4,.25,23)
item('milk_projectile')
start()
for i in range(-3,4):
    x=8+i*1.75;y=6+.39*i*i
    box(x,y,8,2.23,3.65,3.6,4 if abs(i)!=2 else 5,22.5*i if abs(i)<3 else 45*(1 if i>0 else -1))
    box(x,y+.97,6.14,1.35,.34,.22,6)
    if abs(i)==3:box(x+i*.31,y+2,8,1.5,1.6,1.5,9,45)
item('sausage_projectile')
start()
for i in range(-3,4):
    angle=-i*math.pi/8
    x=8+5*math.sin(angle);y=5+5*math.cos(angle)
    for z,w,c in [(8,2.55,20),(7.3,1.94,21),(6.7,1.2,22),(6.32,.48,23)]:
        box(x,y,z,w,9-abs(i),.88,c,i*22.5 if abs(i)<3 else (45 if i>0 else -45))
box(8,4.8,5.8,6,1.3,2,9)
box(8,6.7,4.9,3.4,3.4,3.3,23,45)
box(8,6.7,3.18,2,2,.4,22,45)
item('arctic_shell')
start()
box(8,8,8,14,10,1.25,9)
box(8,8,7.95,13.3,9.35,1.47,1)
for i in [-1,1]:
    box(8+i*3.2,10.6,7,6.9,.45,.3,9,22.5*i)
    box(8+i*4.55,6.5,7,4.1,.27,.3,8,-22.5*i)
    box(8+i*5.5,11.6,7,.69,.69,.35,10,45)
box(8,8,6.6,4,4,.75,3,45)
box(8,8,6.12,3.6,3.6,.4,5,45)
digit(8,8,5.8,.51)
item('banquet_invitation')

def matrix(rot):
    if isinstance(rot,np.ndarray) and rot.ndim==2:return rot
    x,y,z=np.radians(rot)
    a,b,c=np.cos([x,y,z]);u,v,w=np.sin([x,y,z])
    return np.array([[c,-w,0],[w,c,0],[0,0,1]])@np.array([[b,0,v],[0,1,0],[-v,0,b]])@np.array([[1,0,0],[0,a,-u],[0,u,a]])
def render(name,size,angle,tilt,span,center):
    view=matrix((-tilt,angle,0))
    screen=np.zeros((size,size,4),np.uint8)
    depth=np.full((size,size),np.inf)
    for pos,dim,col,rot in proofs[name]:
        m=view@matrix(rot)
        base=view@(np.array(pos)-center)
        for axis in range(3):
            sign=1 if m[2,axis]<0 else -1
            n=m[:,axis]*sign
            if abs(n[2])<.001:continue
            origin=base+n*dim[axis]/2
            uv=np.delete(m*dim,axis,axis=1)
            origin-=uv.sum(axis=1)/2
            origin[:2]=origin[:2]*[size/span,-size/span]+size/2
            uv[:2]*=np.array([size/span,-size/span])[:,None]
            corners=origin[:,None]+uv@np.array([[0,0,1,1],[0,1,0,1]])
            x,y=np.maximum(0,np.floor(corners[:2].min(axis=1)).astype(int))
            X,Y=np.minimum(size,np.ceil(corners[:2].max(axis=1)).astype(int))
            if X<=x or Y<=y:continue
            j,i=np.mgrid[y:Y,x:X].reshape(2,-1)
            a,b=np.linalg.solve(uv[:2],np.array([i+.5-origin[0],j+.5-origin[1]]))
            z=origin[2]+a*uv[2,0]+b*uv[2,1]
            mask=(a>=0)&(a<=1)&(b>=0)&(b<=1)&(z<depth[j,i])
            i=i[mask];j=j[mask];depth[j,i]=z[mask]
            light=.74+.33*max(0,n@[-.5,.82,-.63])
            shade=light*(.88+.19*b[mask]+.08*(np.floor(b[mask]*10)==7))
            screen[j,i,:3]=np.clip(rgb[col]*shade[:,None],0,255)
            screen[j,i,3]=255
    return Image.fromarray(screen)
sheet=Image.new('RGB',(1600,1020),'#130f20')
d=ImageDraw.Draw(sheet)
def label(x,y,text,sz,color='#ffda92',anchor='mm'):
    d.text((x,y),text,anchor=anchor,font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',sz),fill=color)
label(52,53,'67   /   双 主 共 宴     ·     宴 会 厅 藏 品',33,anchor='lm')
label(1540,54,'BANQUET   67      /      MODEL  STUDY       01',21,anchor='rm')
for i,(n,title) in enumerate(zip(['marshal','maestro','echo','relic0'],['狂宴司仪','午夜领舞者','幻宴分身','鎏金宴席核心'])):
    x=44+i*382
    d.rounded_rectangle((x,110,x+365,685),17,fill=['#311527','#28182b','#211942','#371b2c'][i],outline='#62404c',width=2)
    d.ellipse((x+48,550,x+316,595),fill='#140f1e')
    im=render(n,504,15 if i%2 else -15,8,39,[0,17 if i!=3 else 14,0])
    sheet.paste(im,(x-69,98),im)
    label(x+182,632,title,27)
for i,(n,t) in enumerate(zip(list(proofs)[7:],['巧克力红肠拌面','牛奶瓶','红肠','北极贝','会员邀请函'])):
    im=render(n,320,-18 if i!=3 else -6,[26,12,25,9,9][i],19,[8,8,8])
    sm=im.resize((64,64),Image.Resampling.LANCZOS)
    edge=sm.getchannel('A').filter(ImageFilter.MaxFilter(3))
    icon=Image.new('RGBA',sm.size,(28,12,29,255));icon.putalpha(edge);icon.alpha_composite(sm)
    icon.save(res/('textures/item/'+n+'.png'))
    im=icon.resize((215,215),Image.Resampling.NEAREST)
    sheet.paste(im,(80+i*306,713),im)
    label(188+i*306,951,t,23,'#f7e4d6')
sheet.save(root/'atelier.png')
(root/"build").mkdir(exist_ok=True)
sheet.resize((960,612)).save(root/'build/proof.png')
print({k:len(v) for k,v in proofs.items()})

def pose(role,action,time):
    geo=json.loads((res/f'geo/entity/{role}.geo.json').read_text())['minecraft:geometry'][0]
    animid='relic' if role.startswith('relic') else role
    moves=json.loads((res/f'animations/entity/{animid}.animation.json').read_text())['animations'][action]['bones']
    transforms={}
    posed=[]
    count=0
    for b in geo['bones']:
        parent=transforms.get(b.get('parent'),(np.eye(3),np.zeros(3)))
        pv=np.array(b['pivot'])
        channels=moves.get(b['name'],{})
        def value(key,default):
            frames=channels.get(key,{'0':[default]*3})
            return np.array([np.interp(time,list(map(float,frames.keys())),vs) for vs in zip(*frames.values())])
        mat=matrix(value('rotation',0))@np.diag(value('scale',1))
        m=parent[0]@mat
        tr=parent[0]@(pv+value('position',0)-mat@pv)+parent[1]
        transforms[b['name']]=(m,tr)
        for q in b['cubes']:
            pos,dim,col,rot=proofs[role][count];count+=1
            posed.append((m@pos+tr,dim,col,m@matrix(rot)))
    proofs['pose']=posed
sheet=Image.new('RGB',(1440,1000),'#181222')
d=ImageDraw.Draw(sheet)
label(40,48,'67     /     骨骼动作与核心破损分档',30,anchor='lm')
for k,(role,action,t,title) in enumerate([('marshal','welcome',1.3,'鞠躬入席'),('maestro','conduct',.5,'指挥'),('echo','serve',.367,'投掷'),('marshal','finisher_charge',3,'终结蓄力')]+[('relic'+str(i),'pulse'+str(i),0,v) for i,v in enumerate(['80  —  61 HP','60  —  41 HP','40  —  21 HP','20  —  01 HP'])]):
    pose(role,action,t)
    x=k%4*350+20;y=k//4*448+86
    d.rounded_rectangle((x,y,x+332,y+421),16,fill='#2d1d32' if k<4 else '#211d32')
    im=render('pose',410,(-29 if k<4 else -12),10,50 if k<4 else 39,[0,18 if k<4 else 14,0])
    sheet.paste(im,(x-39,y-23),im)
    label(x+166,y+380,title,22)
sheet.save(root/'motions.png')
sheet.resize((864,600)).save(root/'build/motions.png')

