from plan import *
R={};soil=np.zeros((320,320),int);types={};special=collections.Counter();bes=[]
for x in range(14064,14400,16):
 for z in range(-1920,-1584,16):
  n=region(x,z)
  if n not in R:R[n]=(world/'region'/n).read_bytes()
  c=parse(rec(R[n],ind(x,z)))
  for b in c['block_entities']:bes.append(tuple(int(b[a]) for a in 'xyz'))
  for s in c['sections']:
   h=int(s['Y'])
   if not 1<=h<=7:continue
   b=s['block_states'];a=unpack(b)
   for j,t in enumerate(b['palette']):
    name=str(t['Name']).split(':')[-1]
    if name in ['grass_block','dirt','sand','gravel','stone','clay','coarse_dirt','podzol','andesite','granite','diorite','sandstone','deepslate','iron_ore','coal_ore','copper_ore']:
     y,v,u=np.where(a==j);i=u+x-X+160;k=v+z-Z+160;ok=(i>=0)&(i<320)&(k>=0)&(k<320)
     np.maximum.at(soil,(k[ok],i[ok]),16*h+y[ok])
    elif h>=3:special[name]+=np.count_nonzero(a==j)
print(special.most_common(50));print('entities',len(bes),bes[:5]);print(soil.min(),soil.max())
np.save('soil',soil);json.dump({k:hashlib.sha256(v).hexdigest() for k,v in R.items()},open('baseline.json','w'))
