"""Read-only audit of configured outdoor anchors against the named map. Never writes world data."""
import io,json,math,random,struct,sys,zlib
from functools import lru_cache
from pathlib import Path
import nbtlib
ROOT=Path(__file__).resolve().parents[5]
src=ROOT/'config/pvploot/spawn_points.json'
roads=[(p['x'],p['y'],p['z']) for z in json.loads(src.read_text(encoding='utf-8-sig'))['zones'] for p in z['points'] if p.get('tag')=='wild']
random.Random(9538).shuffle(roads)
@lru_cache(100)
def chunk(x,z):
    file=ROOT/'saves/Aurelia/region'/f'r.{x//32}.{z//32}.mca'
    if not file.exists():return {}
    with file.open('rb') as f:
        f.seek(((x%32)+(z%32)*32)*4);h=f.read(4);off=int.from_bytes(h[:3],'big')*4096
        if not off:return {}
        f.seek(off);n,kind=struct.unpack('>IB',f.read(5));raw=f.read(n-1)
    if kind not in (1,2,3):return {}
    return nbtlib.File.parse(io.BytesIO(raw if kind==3 else zlib.decompress(raw,31 if kind==1 else 15)))
def val(storage,i,b):
    per=64//b;return (int(storage[i//per])>>((i%per)*b))&((1<<b)-1)
@lru_cache(2048)
def sect(cx,cz,sy):
    ch=chunk(cx,cz)
    for s in ch.get('sections',[]):
        if int(s['Y'])==sy:
            d=s.get('block_states',{});return d.get('palette',[]),d.get('data',[])
    return [],[]
def block(x,y,z):
    p,d=sect(x//16,z//16,y//16)
    if not len(p):return 'air'
    ind=val(d,((y%16)*16+z%16)*16+x%16,max(4,(len(p)-1).bit_length())) if len(p)>1 else 0
    return str(p[ind]['Name']).split(':')[-1]
@lru_cache(8192)
def top(x,z):
    ch=chunk(x//16,z//16)
    for section in sorted(ch.get('sections',[]),key=lambda s:-int(s['Y'])):
        sy=int(section['Y']);p,d=sect(x//16,z//16,sy)
        if not len(p) or (len(p)==1 and str(p[0]['Name']).split(':')[-1] in ('air','cave_air','void_air')):continue
        for y in range(sy*16+15,sy*16-1,-1):
            if block(x,y,z) not in ('air','cave_air','void_air'):return y+1
    return -1000
def safe(x,y,z):
    for a in (-1,0,1):
        for b in (-1,0,1):
            xx=x+a;zz=z+b
            if top(xx,zz)!=y:return False
            floor=block(xx,y-1,zz)
            if any(k in floor for k in ('lava','water','air','leaves','trapdoor','slab','stairs','wall','fence','bedrock','cactus','magma','campfire','barrier','rail','carpet','glass_pane','grass_path')):return False
    return True
N=min(len(roads),36);ok=[]
for x,y,z in roads[:N]:
    if 13516<=x<=13844 and -2548<=z<=-2060:continue
    v=next(((x+a,y+c,z+b) for a in (2,-2,0,3,-3,1,-1) for b in (2,-2,0,3,-3,1,-1) for c in (0,-1,1) if (a or b) and safe(x+a,y+c,z+b)),None)
    if v:ok.append(v)
print(f'configured_wild={len(roads)} sampled={N} with_conservative_3x3_open_top={len(ok)} verified_examples={ok[:8]}')
if not ok:sys.exit(1)