from avoid import *
import sys
L=set(map(tuple,json.load(open(base/'line.json'))));S=set(map(tuple,json.load(open(base/'skip.json'))))
G={}
for a,b in L|S:G.setdefault(region(a,b),{}).setdefault(ind(a,b),np.zeros((16,16),bool))[b%16,a%16]=1
replace=set('air cave_air void_air water lava ice powder_snow glow_lichen snow pointed_dripstone grass sculk_vein cobweb poppy oxeye_daisy allium tall_grass peony sunflower bubble_column dandelion orange_tulip white_tulip red_tulip lily_of_the_valley seagrass tall_seagrass kelp_plant kelp large_amethyst_bud amethyst_cluster vine azalea cave_vines cave_vines_plant moss_carpet big_dripleaf big_dripleaf_stem flowering_azalea spore_blossom medium_amethyst_bud wild_flax small_dripleaf small_amethyst_bud cornflower fern'.split())
def pack(A,N):
 bits=max(4,(N-1).bit_length());r=64//bits
 d=np.zeros(((4095+r)//r)*r,dtype=np.uint64);d[:4096]=A.ravel()
 return nb.LongArray(np.bitwise_or.reduce(d.reshape(-1,r)<<(np.arange(r,dtype=np.uint64)*bits),1).view('int64'))
def go(n):
 d=(bk/n).read_bytes();new=bytearray(d);count=0;cache={};masks={}
 for k,both in G[n].items():
  c=parse(rec(d,k));assert c['DataVersion']==3465 and c['Status']=='minecraft:full'
  assert set(int(s['Y']) for s in c['sections'])==set(range(-4,127))
  lo=both.copy();hi=M[n].get(k,np.zeros_like(lo))
  for z,x in zip(*np.where(both)):
   lo[z,x]=(int(c['xPos'])*16+x,int(c['zPos'])*16+z) in L
  masks[k]=lo,both,hi
  def hit(t):
   y=int(t['y']);return (lo if y<48 else both if y==48 else hi)[int(t['z'])%16,int(t['x'])%16]
  assert not any(hit(t) for t in c['block_entities'])
  for key in ['block_ticks','fluid_ticks']:
   if key in c:c[key]=nb.List[nb.Compound]([t for t in c[key] if not hit(t)])
  c['isLightOn']=nb.Byte(0);c.pop('Heightmaps',None)
  for s in c['sections']:
   y=int(s['Y']);s.pop('SkyLight',None);s.pop('BlockLight',None)
   mask=np.broadcast_to(lo if y<3 else hi,(16,16,16))
   if y==3:mask=mask.copy();mask[0]=both
   if not mask.any():continue
   b=s['block_states'];p=b['palette'];names=[str(t['Name']).split(':')[1] for t in p]
   if names==['air']:
    key=mask.tobytes()
    if key not in cache:cache[key]=pack(mask,2)
    data=cache[key];count+=int(mask.sum())
   else:
    A=unpack(b)
    assert not set(names[j] for j in np.unique(A[mask]))&protect
    m=mask & np.array([w in replace or w.endswith('_leaves') for w in names])[A]
    if not m.any():continue
    count+=int(m.sum());A[m]=len(p);data=pack(A,len(p)+1)
   p.append(nb.Compound(Name=nb.String('minecraft:barrier')));b['data']=data
  out=io.BytesIO();c.write(out);q=zlib.compress(out.getvalue());record=struct.pack('>IB',len(q)+1,2)+q
  pos=int.from_bytes(d[k*4:k*4+3],'big');size=d[k*4+3];cnt=(len(record)+4095)//4096
  if cnt>size:
   new[pos*4096:(pos+size)*4096]=bytes(size*4096);pos=len(new)//4096;size=cnt
  struct.pack_into('>I',new,k*4,pos*256+size);new[pos*4096:(pos+size)*4096]=record.ljust(size*4096,b'\0')
 (stage/n).write_bytes(new);q=(stage/n).read_bytes();total=0
 for k in range(1024):
  if k not in masks:assert rec(d,k)==rec(q,k);continue
  c=parse(rec(q,k));assert not c['isLightOn'] and c['DataVersion']==3465
  lo,both,hi=masks[k]
  for s in c['sections']:
   y=int(s['Y']);b=s['block_states'];A=unpack(b);mask=np.broadcast_to(lo if y<3 else hi,A.shape)
   if y==3:mask=mask.copy();mask[0]=both
   names=[str(t['Name']).split(':')[1] for t in b['palette']]
   if names[-1]=='barrier':
    v=A==len(names)-1;assert not (v&~mask).any();total+=int(v.sum())
   assert not any(names[j] in replace or names[j].endswith('_leaves') for j in np.unique(A[mask]))
 assert total==count
 return n,[len(masks),count,hashlib.sha256(q).hexdigest()]
if __name__=='__main__':
 stage.mkdir(exist_ok=True)
 with mp.Pool(5) as pool:R=dict(pool.map(go,G))
 print(len(R),sum(v[0]for v in R.values()),sum(v[1]for v in R.values()))
 json.dump(R,open(base/'verified.json','w'))
