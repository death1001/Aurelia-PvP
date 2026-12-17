from plan import *
import codec,os,sys,struct,shutil
from safe import copy
bk=Path(Path('current.txt').read_text() if Path('current.txt').exists() else 'backup');stage=Path('stage');stage.mkdir(exist_ok=True)
p,C=pickle.load(open('wall','rb'));codec.p=p
lut={(s,tuple(sorted(d.items()))):i for i,(s,d) in enumerate(p[1:],1)}
def read(s):
 b=s['block_states'];idx=[]
 for t in b['palette']:
  k=str(t['Name']),tuple(sorted((str(a),str(b))for a,b in t.get('Properties',{}).items()))
  if k not in lut:lut[k]=len(p);p.append((k[0],dict(k[1])))
  idx.append(lut[k])
 return np.array(idx,dtype=np.uint16)[codec.decode(b)].reshape(16,16,16)
def part(n):
 d=(bk/n).read_bytes();new=bytearray(d);expected={};touch=collections.Counter()
 _,a,b,_=n.split('.')
 for k in range(1024):
  x=int(a)*32+k%32;z=int(b)*32+k//32
  if (x,z) not in C:continue
  A=C[x,z];c=parse(rec(d,k));assert c['Status']=='minecraft:full' and c['DataVersion']==3465 and (c['xPos'],c['zPos'])==(x,z)
  def hit(t):
   y=int(t['y']);return 0<=y<352 and A[int(t['z'])%16,int(t['x'])%16,y]
  for t in c['block_entities']:
   if hit(t):print('entity',n,t['id'],t['x'],t['y'],t['z'],flush=True);assert str(t['id']) in ['minecraft:sculk_sensor','minecraft:sculk_catalyst','minecraft:sculk_shrieker','minecraft:bee_nest']
  for key in ('block_ticks','fluid_ticks','block_entities'):
   c[key]=nb.List[nb.Compound]([t for t in c.get(key,[]) if not hit(t)])
  c['isLightOn']=nb.Byte(0);c.pop('Heightmaps',None);expected[k]={}
  for s in c['sections']:
   s.pop('BlockLight',None);s.pop('SkyLight',None)
   y=int(s['Y'])
   if not 0<=y<22:continue
   V=A[:,:,y*16:y*16+16].transpose(2,0,1);M=V>0
   if not M.any():continue
   old=read(s);ids,counts=np.unique(old[M],return_counts=True)
   for j,count in zip(ids,counts):touch[p[j][0]]+=int(count)
   old[M]=V[M];s['block_states']=codec.encode(old);expected[k][y]=old
  out=io.BytesIO();c.write(out);q=zlib.compress(out.getvalue());record=struct.pack('>IB',len(q)+1,2)+q
  pos=int.from_bytes(d[k*4:k*4+3],'big');size=d[k*4+3];cnt=(len(record)+4095)//4096
  if cnt>size:
   new[pos*4096:(pos+size)*4096]=bytes(size*4096);pos=len(new)//4096;size=cnt
  struct.pack_into('>I',new,k*4,pos*256+size);new[pos*4096:(pos+size)*4096]=record.ljust(size*4096,b'\0')
 (stage/n).write_bytes(new)
 q=(stage/n).read_bytes()
 for k in range(1024):
  if k not in expected:assert rec(d,k)==rec(q,k);continue
  c=parse(rec(q,k));assert c['DataVersion']==3465 and not c['isLightOn'] and 'Heightmaps' not in c
  for s in c['sections']:
   assert 'BlockLight' not in s and 'SkyLight' not in s
   y=int(s['Y'])
   if y in expected[k]:assert np.array_equal(read(s),expected[k][y])
 print(n,len(expected),flush=True)
 return n,len(expected),touch,hashlib.sha256(q).hexdigest()
if __name__=='__main__':
 names=sorted(set(region(x*16,z*16)for x,z in C))
 with mp.Pool(4) as pool:res=pool.map(part,names)
 hist=collections.Counter()
 for n,l,t,h in res:hist.update(t)
 assert sum(l for n,l,t,h in res)==len(C)
 print(hist)
 json.dump({n:[l,h]for n,l,t,h in res},open('verified.json','w'))

