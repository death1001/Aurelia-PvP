from safe import *
from lib import ox,oy,oz
import pickle,collections,struct,sys
v,p,H,P=pickle.load(open('city.dat','rb'))
reg=set(json.load(open('reg.json')))
def entity(n):
 if n.endswith('_bed'):return 'minecraft:bed'
 if n.split(':')[-1] in ('bell','campfire','jukebox','globe','clock_block','wind_vane','stove'):return n
be=[entity(n) for n,k in p];belut=np.array([bool(t) for t in be])
def block(i):
 n,k=p[i];c=nb.Compound(Name=nb.String(n))
 if k:c['Properties']=nb.Compound({u:nb.String(w) for u,w in k.items()})
 return c
def decode(b):
 n=len(b['palette']);assert 0<n<=4096
 if n==1:return np.zeros(4096,int)
 bits=max(4,(n-1).bit_length());r=64//bits
 d=np.array(b['data'],dtype=np.int64).view(np.uint64)
 assert len(d)==(4095+r)//r
 u=((d[:,None]>>(np.arange(r,dtype=np.uint64)*bits))&((1<<bits)-1)).flatten()[:4096]
 assert u.max()<n
 return u
def encode(A):
 ids,I=np.unique(A.ravel(),return_inverse=True)
 b=nb.Compound(palette=nb.List[nb.Compound]([block(i) for i in ids]))
 if len(ids)>1:
  bits=max(4,(len(ids)-1).bit_length());r=64//bits
  d=np.zeros(((4095+r)//r)*r,dtype=np.uint64);d[:4096]=I
  b['data']=nb.LongArray(np.bitwise_or.reduce(d.reshape(-1,r)<<(np.arange(r,dtype=np.uint64)*bits),1).view('int64'))
 return b
def stage():
 changes={}
 for i in (26,27):
  for k in range(1024):
   x=512*i+(k%32)*16;z=-3072+k//32*16
   a=x-ox+128;b=z-oz+128
   if a+16<=0 or b+16<=0 or a>=256 or b>=288:continue
   cells={}
   for h in range(28,41):
    u=h*16-oy+96
    A=np.zeros((16,16,16),np.uint16)
    A[:,max(0,-b):min(16,288-b),max(0,-a):min(16,256-a)]=v[u:u+16,max(0,b):b+16,max(0,a):a+16]
    if A.any():cells[h]=A
   if cells:changes[i,k]=(x,z,cells)
 assert sum(np.count_nonzero(A) for x,z,C in changes.values() for A in C.values())==np.count_nonzero(v)
 return changes
def edit(r,x,z,C):
 assert 13696<=x<13952
 c=parse(r);assert c['xPos']==x//16 and c['zPos']==z//16 and c['Status']=='minecraft:full' and c['DataVersion']==3465
 assert set(int(s['Y']) for s in c['sections'])==set(range(-4,127))
 bes=nb.List[nb.Compound](c['block_entities'])
 for s in c['sections']:
  s.pop('BlockLight',None);s.pop('SkyLight',None)
  h=int(s['Y'])
  if h not in C:continue
  A=C[h];assert all(t['Name']=='minecraft:air' for t in s['block_states']['palette'])
  s['block_states']=encode(A)
  for j,m,w in zip(*np.where(belut[A])):
   name=be[A[j,m,w]]
   tag=nb.Compound(id=nb.String(name),x=nb.Int(x+int(w)),y=nb.Int(16*h+int(j)),z=nb.Int(z+int(m)),keepPacked=nb.Byte(0))
   if name=='minecraft:campfire':
    tag.update(Items=nb.List[nb.Compound]([]),CookingTimes=nb.IntArray([0]*4),CookingTotalTimes=nb.IntArray([0]*4))
   if name=='farmersdelight:stove':
    tag.update(Inventory=nb.Compound(Size=nb.Int(6),Items=nb.List[nb.Compound]([])),CookingTimes=nb.IntArray([0]*6),CookingTotalTimes=nb.IntArray([0]*6))
   bes.append(tag)
 c['block_entities']=bes;c['isLightOn']=nb.Byte(0);c.pop('Heightmaps',None)
 out=io.BytesIO();c.write(out);d=zlib.compress(out.getvalue(),6)
 return struct.pack('>IB',len(d)+1,2)+d
changes=stage()
def build(i):
 n=filename(i);d=(backup/n).read_bytes();out=bytearray(d)
 for (rx,k),(x,z,C) in changes.items():
  if i!=rx:continue
  old=rec(d,k);new=edit(old,x,z,C);cnt=(len(new)+4095)//4096;assert cnt<256
  pos=int.from_bytes(d[k*4:k*4+3],'big');size=d[k*4+3]
  if cnt>size:
   out[pos*4096:(pos+size)*4096]=bytes(size*4096)
   pos=len(out)//4096;size=cnt
  struct.pack_into('>I',out,k*4,pos*256+size)
  out[pos*4096:(pos+size)*4096]=new.ljust(size*4096,b'\0')
 Path(n).write_bytes(out)
def verify(i,path):
 n=filename(i);d=(backup/n).read_bytes();q=(path/n).read_bytes();count=blocks=untouched=entities=0;seen=set();sectors=set();states=set()
 for k in range(1024):
  r=rec(q,k);old=rec(d,k)
  if r:
   pos=int.from_bytes(q[k*4:k*4+3],'big');size=q[4*k+3];assert pos>=2 and len(r)<=size*4096 and (pos+size)*4096<=len(q)
   for u in range(pos,pos+size):assert u not in sectors;sectors.add(u)
  if (i,k) not in changes:
   assert old==r and q[k*4:k*4+4]==d[k*4:k*4+4];untouched+=bool(r);continue
  count+=1;x,z,C=changes[i,k];c=parse(r);o=parse(old)
  assert 'Heightmaps' not in c and c['isLightOn']==0 and c['DataVersion']==3465 and len(c['sections'])==131
  orig={int(s['Y']):s for s in o['sections']};actual={(int(t['x']),int(t['y']),int(t['z'])):t['id'] for t in c['block_entities']}
  for s in c['sections']:
   h=int(s['Y']);b=s['block_states'];idx=decode(b)
   assert 'SkyLight' not in s and 'BlockLight' not in s
   if h not in C:
    assert b==orig[h]['block_states'];continue
   A=C[h];ids=np.unique(A)
   assert len(ids)==len(b['palette']) and np.array_equal(ids[idx],A.ravel())
   for ident,t in zip(ids,b['palette']):
    assert t==block(ident) and t['Name'] in reg
    if t['Name'].endswith('_leaves'):assert t['Properties']['persistent']=='true'
    if ident:seen.add(str(t['Name']));states.add(int(ident))
   for j,m,w in zip(*np.where(belut[A])):
    assert actual[x+int(w),16*h+int(j),z+int(m)]==be[A[j,m,w]];entities+=1
   blocks+=int(np.count_nonzero(A))
 print(n,count,untouched,blocks,entities,len(seen),len(states),flush=True)
 return dict(changed=count,intact=untouched,placed=blocks,entities=entities,sha256=hashlib.sha256(q).hexdigest())
if __name__=='__main__':
 if 'commit' not in sys.argv:
  with lock():
   backup.mkdir()
   for i in [26,27]:
    n=filename(i);src=world/'region'/n
    assert hashlib.sha256(src.read_bytes()).hexdigest()==json.load(open('baseline.json'))[n]
    copy(src,backup/n)
  for i in [26,27]:build(i);verify(i,Path('.'))
 else:
  with lock():
   dr=world/'region'
   for i in [26,27]:
    n=filename(i);assert (dr/n).read_bytes()==(backup/n).read_bytes()
    verify(i,Path('.'))
   try:
    for i in [26,27]:copy(Path(filename(i)),dr/filename(i))
    report={i:verify(i,dr) for i in [26,27]}
    assert sum(t['placed'] for t in report.values())==np.count_nonzero(v)
    json.dump(report,open('verified.json','w'),indent=2)
   except BaseException:
    for i in [26,27]:copy(backup/filename(i),dr/filename(i))
    raise

