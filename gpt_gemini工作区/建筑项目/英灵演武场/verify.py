from pathlib import Path
from nbtlib import File
import zlib,io,struct,json,numpy as np,sys
from collections import deque
out=Path(__file__).resolve().parent/'build'
path=Path(sys.argv[1]) if len(sys.argv)>1 else out
src=np.load(out/'blocks.npy',mmap_mode='r')
names=json.loads((out/'palette.json').read_text())
v=np.zeros_like(src)
count=0
for region in (path/'dimensions/aurelia/training_ground/region').glob('*.mca'):
    buf=region.read_bytes()
    for i in range(1024):
        start=int.from_bytes(buf[i*4:i*4+3],'big')*4096
        if not start:continue
        n,compression=struct.unpack_from('>IB',buf,start)
        assert compression==2
        f=File.parse(io.BytesIO(zlib.decompress(buf[start+5:start+4+n])))
        x,z=int(f['xPos']),int(f['zPos'])
        assert i==(x%32+32*(z%32)) and region.name==f'r.{x//32}.{z//32}.mca'
        assert f['DataVersion']==3465 and f['Status']=='minecraft:full'
        count+=1
        for sec in f['sections']:
            bs=sec['block_states']
            ids=[names.index(b['Name'][10:]+('['+','.join(k+'='+val for k,val in b['Properties'].items())+']' if 'Properties' in b else '')) for b in bs['palette']]
            if len(ids)==1:a=ids[0]
            else:
                bits=max(4,(len(ids)-1).bit_length())
                longs=np.asarray(bs['data']).astype(np.uint64)[:,None]
                indexes=((longs>>(np.arange(64//bits,dtype=np.uint64)*bits))&((1<<bits)-1)).flatten()[:4096]
                a=np.array(ids)[indexes].reshape(16,16,16)
            y=(int(sec['Y'])-4)*16
            v[y:y+16,336+z*16:352+z*16,272+x*16:288+x*16]=a
assert np.array_equal(v,src)
print(count,'chunks verified,',np.count_nonzero(v),'non-air blocks')
# Conservative walking check. Allow one-block climb; ignore flowers, exclude water, foliage and slabs.
w=v[148:210]
empty=np.isin(w,[0,24,25])
ok=(~np.isin(w[:-3],[0,20,21,22,24,25])) & empty[1:-2] & empty[2:-1] & empty[3:]
start=(0,166,44)
def top(x,y,z):return y+(.5 if v[y,z+336,x+272]==32 else 1)
def walk(x,y,z):return ok[y-148,z+336,x+272]
assert walk(*start)
q=deque([start]);seen={start}
while q:
    x,y,z=q.popleft()
    for X,Z in [(x+1,z),(x-1,z),(x,z-1),(x,z+1)]:
        for Y in (y,y+1,y-1):
            a=(X,Y,Z)
            if 148<=Y<207 and a not in seen and walk(*a) and abs(top(*a)-top(x,y,z))<=1:seen.add(a);q.append(a)
for target in [(0,152,-192),(152,160,12),(-152,160,0),(-168,184,-152),(-112,164,120),(112,156,120),(-36,160,15),(36,160,-15),(0,160,14),(0,199,-68),(19,199,-74),(-19,199,-74)]:
    print((target[0],target[1]+64,target[2]), target in seen)
    assert target in seen
print(len(seen),'reachable floor blocks')



zz,xx=np.ogrid[-75:76,-75:76]
assert not v[153:256,69:220,197:348][:,zz*zz+xx*xx<=75**2].any(), '75m circle occupied'
for x in (119,141,163,185):
    assert not v[162:165,263:365,272+x-2:272+x+3].any(), 'firing lane blocked'
print('75m radius open to sky; four 5-wide lanes clear')
