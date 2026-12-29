"""Read only the public surface from individual Anvil chunk records, never opening a world for play.
One pixel per world column, north up. No player, entity, container or waypoint data exported."""
import io, json, hashlib, struct, zlib
from pathlib import Path
import nbtlib, numpy as np
from PIL import Image
P=Path(__file__).resolve().parents[2]; WORLD=P.parents[2]/'saves/Aurelia'
OUT=P/'src/main/resources/assets/pvpbattle/textures/map_survey'
OUT.mkdir(parents=True,exist_ok=True)
spec=[('training',-304,-370,834,630,180,420), ('court_south',13807,-2772,35,41,64,170),('court_west',13723,-2859,23,23,68,170),('court_east',13903,-2859,23,23,120,170)]
air={'air','cave_air','void_air','light','structure_void','barrier','string','tripwire'}
colors=[('obsidian|blackstone|black_|basalt|coal|deepslate',0x34394C),('red_nether|crimson|nether_brick|netherrack',0x743946),('gold|yellow|honey|lightning_rod',0xEFB956),('lava|shroomlight|magma|fire|orange',0xF39348),('quartz|white|calcite|diorite|iron_block|snow',0xD9D6CF),('sandstone|end_stone|birch',0xD8C8A1),('deepslate|gray|andesite|cobble|stone_brick',0x697482),('lantern|glowstone|end_rod',0xE3C77D),('glass|prismarine|cyan|light_blue|ice|diamond',0x70A6B2),('water',0x4F86B5),('moss|leaves|grass|azalea|lime',0x73916A),('spruce|dark_oak|chest|barrel',0x735A4C),('wood|oak|planks|dirt',0xA18364),('red|brick',0xA35758),('sand|copper|terracotta',0xBE9C74),('blue|lapis',0x506C93),('purple|amethyst',0x9773A7),('stone|gravel',0x93928E)]
def color(n):
 for keys,c in colors:
  if any(k in n for k in keys.split('|')):return (c>>16,(c>>8)&255,c&255)
 return (152,153,148)
files={}
def chunk(path,cx,cz):
 f=files.get(path)
 if f is None:
  if not path.is_file():return
  f=files[path]=path.open('rb')
 f.seek(4*((cx&31)+(cz&31)*32));v=int.from_bytes(f.read(4),'big')
 if not v:return
 f.seek((v>>8)*4096);size,typ=struct.unpack('>IB',f.read(5));assert typ==2 and size<=((v&255)*4096-4)
 c=nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))
 assert (int(c['xPos']),int(c['zPos']))==(cx,cz)
 return c
def surface(c,lo,hi):
 h=np.full((16,16),-3000,'i2');rgb=np.zeros((16,16,3),'u1')
 for s in sorted(c['sections'],key=lambda t:-int(t['Y'])):
  sy=int(s['Y'])*16;b=s.get('block_states')
  if b is None or sy+15<lo or sy>hi:continue
  names=[str(i['Name']).split(':')[-1] for i in b['palette']]
  valid=np.asarray([n not in air for n in names])
  if not valid.any(): continue
  if len(names)==1:a=np.zeros((16,16,16),'u2')
  else:
   bits=max(4,(len(names)-1).bit_length());r=64//bits
   d=np.asarray(b['data'],dtype='i8').view('u8')
   a=((d[:,None]>>(np.arange(r,dtype='u8')*bits))&((1<<bits)-1)).ravel()[:4096].reshape(16,16,16)
  sub=valid[a];sub[:max(0,lo-sy)]=False
  if hi<sy+15:sub[hi-sy+1:]=False
  m=sub.any(0)&(h==-3000)
  if not m.any():continue
  z,x=np.where(m);yy=15-np.argmax(sub[::-1,z,x],axis=0)
  h[z,x]=yy+sy;rgb[z,x]=np.asarray([color(n) for n in names],dtype='u1')[a[yy,z,x]]
 return h,rgb
report={}
for name,x0,z0,w,l,lo,hi in spec:
 path=WORLD/('dimensions/aurelia/training_ground/region' if name=='training' else 'region')
 h=np.full((l,w),-3000,'i2');rgb=np.zeros((l,w,3),'u1');chunks=0
 for cx in range(x0//16,(x0+w-1)//16+1):
  for cz in range(z0//16,(z0+l-1)//16+1):
   c=chunk(path/f'r.{cx//32}.{cz//32}.mca',cx,cz)
   if c is None:continue
   chunks+=1;ch,cc=surface(c,lo,hi)
   x,z=cx*16,cz*16;sx,sz=max(x,x0),max(z,z0);ex,ez=min(x+16,x0+w),min(z+16,z0+l)
   h[sz-z0:ez-z0,sx-x0:ex-x0]=ch[sz-z:ez-z,sx-x:ex-x]
   rgb[sz-z0:ez-z0,sx-x0:ex-x0]=cc[sz-z:ez-z,sx-x:ex-x]
 valid=h>-3000;assert valid.sum()>200, (name,valid.sum())
 # Dual-axis lighting/shading, computed in a wider type to avoid height wrap.
 north=np.roll(h.astype('i4'),1,0);west=np.roll(h.astype('i4'),1,1)
 north[0]=h[0];west[:,0]=h[:,0]
 shade=1+np.clip(h-north,-5,5)*.030+np.clip(h-west,-4,4)*.018
 rgb=np.clip(rgb*shade[:,:,None],0,255).astype('u1')
 rgba=np.dstack([rgb,np.where(valid,226,0).astype('u1')])
 if name!='training':
  # feather local survey sheets into native FTB terrain at their boundaries
  yy,xx=np.indices((l,w));edge=np.minimum(np.minimum(xx,w-1-xx),np.minimum(yy,l-1-yy));rgba[:,:,3]=(rgba[:,:,3]*np.minimum(1,edge/4)).astype('u1')
 out=OUT/f'{name}.png';Image.fromarray(rgba).save(out,optimize=True)
 report[name]={'origin':[x0,z0],'size':[w,l],'height_filter':[lo,hi],'read_chunks':chunks,'nonempty_columns':int(valid.sum()),'surface_range':[int(h[valid].min()),int(h[valid].max())],'sha256':hashlib.sha256(out.read_bytes()).hexdigest()}
 print(name,report[name],flush=True)
for f in files.values():f.close()
(P/'tools/map/survey.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
