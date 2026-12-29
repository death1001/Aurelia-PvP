"""Offline single-region transaction. Requires exclusive session.lock held by caller."""
from pathlib import Path
import sys,io,zlib,struct,collections,time,hashlib,json,shutil
import numpy as np
import nbtlib
from nbtlib import Compound,List,LongArray,String,Byte
P=Path(__file__).resolve().parent
W=P.parents[2]/'saves/Aurelia'
ORIGIN=(14652,-36,-2180)
REG=W/'region/r.28.-5.mca'
src=nbtlib.load(P/'tribunal.nbt')
pal=src['palette']
edits=collections.defaultdict(dict)
for b in src['blocks']:
 x,y,z=(int(a)+v for a,v in zip(b['pos'],ORIGIN))
 edits[(x//16,z//16)][x,y,z]=pal[int(b['state'])]
assert len(edits)<=16
assert all((cx//32,cz//32)==(28,-5) for cx,cz in edits)
old=REG.read_bytes();assert len(old)%4096==0
def sector(cx,cz):
 i=((cx&31)+(cz&31)*32)*4
 off,n=(int.from_bytes(old[i:i+3],'big'),old[i+3])
 assert off>=2 and n>0
 return i,off,n
def unpack(cx,cz):
 i,off,n=sector(cx,cz);s=off*4096
 size,t=struct.unpack('>IB',old[s:s+5]);assert t==2 and size<=n*4096-4
 return nbtlib.File.parse(io.BytesIO(zlib.decompress(old[s+5:s+4+size])))
def decode(b):
 pp=list(b['palette']);n=len(pp)
 if n==1:return pp,np.zeros(4096,dtype='u2')
 bits=max(4,(n-1).bit_length());per=64//bits
 arr=np.asarray(b['data'],dtype='i8').view('u8')
 val=((arr[:,None]>>(np.arange(per,dtype='u8')*bits))&((1<<bits)-1)).ravel()[:4096]
 return pp,val.copy()
def encode(pp,a):
 # Retain original indices and ordering (only changed section contents). Repack Mojang no-cross-long layout.
 n=len(pp);bits=max(4,(n-1).bit_length());per=64//bits
 a=np.pad(a.astype('u8'),(0,(-len(a))%per))
 words=np.bitwise_or.reduce(a.reshape(-1,per)<<(np.arange(per,dtype='u8')*bits),axis=1)
 return Compound({'palette':List[Compound](pp),'data':LongArray(words.view('i8'))})
result=bytearray(old);replaced=0
for (cx,cz),change in sorted(edits.items()):
 c=unpack(cx,cz)
 assert str(c['Status'])=='minecraft:full' or str(c['Status'])=='full',c['Status']
 assert int(c['xPos'])==cx and int(c['zPos'])==cz
 for obj in c.get('block_entities',[]):
  assert (int(obj['x']),int(obj['y']),int(obj['z'])) not in change
 groups=collections.defaultdict(dict)
 for (x,y,z),b in change.items():
  groups[y//16][((y&15)*256+(z&15)*16+(x&15))]=b
 for sec in c['sections']:
  sy=int(sec['Y'])
  if sy not in groups:continue
  b=sec['block_states'];pp,a=decode(b)
  for idx,state in groups.pop(sy).items():
   before=pp[int(a[idx])];assert str(before['Name'])=='minecraft:stone',(cx,cz,sy,before)
   for j,v in enumerate(pp):
    if v==state:break
   else:j=len(pp);pp.append(state)
   a[idx]=j;replaced+=1
  sec['block_states']=encode(pp,a)
  # Old stone light arrays must not be reused; engine relights this chunk and its boundary.
  sec.pop('BlockLight',None);sec.pop('SkyLight',None)
 assert not groups
 c['isLightOn']=Byte(0)
 # Compare decoded exact voxel-by-voxel before accepting compressed bytes.
 for sec in c['sections']:
  sy=int(sec['Y'])
  want={(y&15)*256+(z&15)*16+(x&15):b for (x,y,z),b in change.items() if y//16==sy}
  if want:
   pp,a=decode(sec['block_states'])
   assert all(pp[int(a[i])]==b for i,b in want.items())
 out=io.BytesIO();c.write(out);data=zlib.compress(out.getvalue(),6)
 record=struct.pack('>IB',len(data)+1,2)+data
 padded=record+b'\0'*((-len(record))%4096);n=len(padded)//4096;assert n<=255
 i,off,oldn=sector(cx,cz)
 # Append instead of overwriting sectors. All nonmodified region chunks unchanged byte-for-byte.
 start=len(result)//4096;result.extend(padded)
 result[i:i+4]=start.to_bytes(3,'big')+bytes([n])
 result[4096+i:4100+i]=int(time.time()).to_bytes(4,'big')
assert replaced==len(src['blocks'])
touched={((cx&31)+(cz&31)*32)*4 for cx,cz in edits}
for i in range(0,4096,4):
 if i not in touched:assert result[i:i+4]==old[i:i+4] and result[i+4096:i+4100]==old[i+4096:i+4100]
assert result[8192:len(old)]==old[8192:]
report={'chunks':len(edits),'changed_blocks':replaced,'before_sha256':hashlib.sha256(old).hexdigest(),'after_sha256':hashlib.sha256(result).hexdigest(),'region':REG.name,'mode':'preview'}
if '--apply' in sys.argv:
 backup=Path(sys.argv[sys.argv.index('--apply')+1]).resolve()
 assert backup.parent==P.parents[2]/'backups' and not backup.exists()
 backup.mkdir();(backup/REG.name).write_bytes(old)
 pending=REG.with_suffix('.tribunal-tmp')
 assert not pending.exists() and REG.read_bytes()==old
 pending.write_bytes(result)
 assert pending.read_bytes()==result
 pending.replace(REG)
 assert REG.read_bytes()==result
 report['mode']='installed'
 (backup/'transaction.json').write_text(json.dumps(report,indent=2),encoding='utf8')
 print('Backup',backup)
print(json.dumps(report,indent=2))
