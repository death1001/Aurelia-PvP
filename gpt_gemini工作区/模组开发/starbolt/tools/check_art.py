from pathlib import Path
import json, zipfile, io, itertools
import numpy as np
from PIL import Image,ImageDraw,ImageFont
base=Path(__file__).resolve().parents[1]
jar=base.parents[2]/'mods/starbolt-1.0.0.jar'
assert jar.read_bytes()==(base/'build/libs'/jar.name).read_bytes()
z=zipfile.ZipFile(jar)
assert not z.testzip()
for file in (base/'src/main/resources/assets').rglob('*'):
    if file.is_file():assert z.read(file.relative_to(base/'src/main/resources').as_posix())==file.read_bytes()
for name in ['ArrowRenderer','VfxRenderer','Hud','Hud$ModelSetup','Draw','Draw$Layer']:
    assert z.read('pvp/starbolt/client/Starbolt'+name+'.class')
def texture(name):
    return Image.open(io.BytesIO(z.read('assets/starbolt/textures/'+name+'.png'))).convert('RGBA')
def rot(axis,degrees):
    c,s=np.cos(np.radians(degrees)),np.sin(np.radians(degrees))
    m=np.array([[1.,0,0],[0,c,-s],[0,s,c]])
    return np.roll(m,(axis,axis),(0,1))
def render(suffix,rx,ry):
    obj=json.loads(z.read('assets/starbolt/models/item/starbolt_crossbow'+suffix+'.json'))
    atlas=np.array(texture(obj['textures']['body'].split(':')[1]))
    assert atlas.shape==(64,64,4)
    faces=[]
    for box in obj['elements']:
        lo,hi=map(np.array,[box['from'],box['to']])
        assert np.all((-16<=lo)&(lo<hi)&(hi<=32))
        for axis,pair in enumerate([('west','east'),('down','up'),('north','south')]):
            for end,face in enumerate(pair):
                v=np.array([lo,lo,lo],float)
                v[:,axis]=[lo,hi][end][axis]
                for i in (1,2):
                    k=(axis+i)%3
                    v[i,k]=hi[k]
                if 'rotation' in box:
                    r=box['rotation']
                    v=(v-r['origin'])@rot('xyz'.index(r['axis']),r['angle']).T+r['origin']
                v=(v-8)@rot(1,ry).T@rot(0,rx).T
                faces.append((v,box['faces'][face]['uv'],1 if not box.get('shade',True) else [.75,.99,.86][axis]))
    pts=np.vstack([np.vstack((v,v[1]+v[2]-v[0])) for v,_,_ in faces])
    scale=1050/np.ptp(pts[:,:2],axis=0).max()
    center=(pts.min(0)+pts.max(0))/2
    img=np.zeros((1100,1100,4),np.uint8)
    depth=np.full((1100,1100),-1e6)
    for v,uv,l in faces:
        v=(v-center)*[scale,-scale,scale]+[550,550,0]
        m=(v[1:]-v[0]).T
        if abs(np.linalg.det(m[:2]))<.01:continue
        corners=np.vstack((v,v[1]+v[2]-v[0]))
        x,y=corners.min(0)[:2].astype(int)
        X,Y=corners.max(0)[:2].astype(int)+1
        j,i=np.mgrid[y:Y,x:X]
        a,b=np.linalg.inv(m[:2])@np.stack([(i-v[0,0]).flatten(),(j-v[0,1]).flatten()])
        a,b=a.reshape(i.shape),b.reshape(i.shape)
        h=v[0,2]+m[2,0]*a+m[2,1]*b
        ok=(a>=0)&(b>=0)&(a<1)&(b<1)&(h>depth[j,i])
        depth[j[ok],i[ok]]=h[ok]
        img[j[ok],i[ok]]=atlas[(uv[1]*4+16*b[ok]).astype(int),(uv[0]*4+16*a[ok]).astype(int)]*[l,l,l,1]
    return Image.fromarray(img)
board=Image.new('RGB',(1280,780),'#0c1425')
d=ImageDraw.Draw(board)
def label(x,y,s,size=18,c='#acd2e2'):
    d.text((x,y),s,c,ImageFont.truetype('C:/Windows/Fonts/arialbd.ttf',size))
def place(im,x,y,k):
    im=im.resize((k,k),Image.Resampling.LANCZOS)
    board.paste(im,(x,y),im)
label(42,30,'STARBOLT    /    REPEATER',29,'#7fffe4')
label(43,75,'01    STANDARD                                        65 PARTS')
label(677,75,'02    OVERDRIVE',18,'#ffe066')
place(render('',32,135),55,101,513)
place(render('_overdrive',48,33),660,101,513)
d.line((42,620,1238,620),'#395169',2)
for i,name in enumerate(['slide','tether','overdrive']):
    im=texture('gui/'+name)
    assert im.size==(48,48)
    place(im,42+i*128,643,86)
    label(78+i*128,737,'ZXC'[i])
for i,name in enumerate(['ring','tether','burst','wing','shard','trail']):
    im=texture('effect/'+name)
    if i<2:place(im,475+i*166,636,128)
    elif i<4:place(im,490+i*166,636,128)
texture('entity/starbolt_arrow').load()
board.save(base/'starbolt-preview.png')
print('Installed resources, archive and client classes verified')
