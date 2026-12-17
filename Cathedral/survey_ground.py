from scan import *
from safe import copy
n='r.26.-5.mca';live=world/'region'/n;work=Path('ground');work.mkdir(exist_ok=True)
if __name__=='__main__':
 with lock():
  assert not (work/n).exists();copy(live,work/n)
 d=(work/n).read_bytes();ref=Path(n).read_bytes();h=np.zeros((512,512),int);counts=collections.Counter();dif=collections.Counter();bes=[]
 for k in range(1024):
  c=parse(rec(d,k));x=k%32*16;z=k//32*16
  if rec(d,k)!=rec(ref,k):
   o=parse(rec(ref,k));os={int(s['Y']):s for s in o['sections']}
   for s in c['sections']:
    y=int(s['Y'])
    if y>=22 and s['block_states']!=os[y]['block_states']:
     b=s['block_states'];a=os[y]['block_states'];names=[str(p['Name']) for p in b['palette']];old=[str(p['Name']) for p in a['palette']]
     u=np.array(names)[unpack(b)];v=np.array(old)[unpack(a)];dif.update(zip(v[u!=v].tolist(),u[u!=v].tolist()))
  for t in c['block_entities']:
   if int(t['y'])>40:bes.append((str(t['id']),int(t['x']),int(t['y']),int(t['z'])))
  for s in c['sections']:
   y=int(s['Y'])
   if not 1<=y<=15:continue
   b=s['block_states'];names=[str(p['Name']) for p in b['palette']]
   if names==['minecraft:air']:continue
   a=unpack(b);ids=np.array([t.split(':')[-1] in 'stone dirt grass_block sand gravel podzol clay sandstone andesite granite diorite coarse_dirt deepslate snow_block'.split() for t in names])
   j,i,l=np.where(ids[a]);np.maximum.at(h,(i+z,l+x),j+16*y)
   if y>=3:
    for t,q in zip(names,np.bincount(a.flat)):counts[t]+=int(q)
 print('diff',dif.most_common(15),sum(dif.values()),'BE',len(bes),bes[:12]);print(counts.most_common(35))
 np.save('ground/heights',h)
 for j in range(16,510,32):print(j-256,*h[j,160:512:24])

