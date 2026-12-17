from scan import *
import math, multiprocessing as mp
P=[(13680,-3344),(15296,-3344),(15296,-2384),(15048,-2384),(15048,-1712),(14720,-1712),(14720,-1360),(13312,-1360),(13312,-2800),(13592,-2800),(13592,-3176),(13680,-3176)]
gates={0:14304,1:-2784,6:14304,7:-2304}
area=collections.defaultdict(set)
for i,((x,z),(X,Z)) in enumerate(zip(P,P[1:]+P[:1])):
 for u in range(min(x,X)-18,max(x,X)+19,16):
  for v in range(min(z,Z)-18,max(z,Z)+19,16):
   for a in (u,u+15):
    for b in (v,v+15):area[region(a,b)].add(ind(a,b))
def scanone(n):
 d=(world/'region'/n).read_bytes();out={};bad=[];names=collections.Counter()
 for k in sorted(area[n]):
  r=rec(d,k);c=parse(r) if r else {}
  if c.get('Status')!='minecraft:full' or c['DataVersion']!=3465:bad.append(k);continue
  h=np.zeros((16,16),int)
  for s in c['sections']:
   Y=int(s['Y'])
   if not 0<=Y<=24:continue
   t=s['block_states'];p=[str(q['Name'])[10:] for q in t['palette']]
   if p==['air']:continue
   a=unpack(t);ids=np.array([w in 'stone dirt grass_block sand gravel podzol clay sandstone andesite granite diorite coarse_dirt deepslate snow_block terracotta red_sand tuff packed_ice mycelium moss_block dirt_path'.split() for w in p])
   j,b,l=np.where(ids[a]);np.maximum.at(h,(b,l),j+16*Y)
   if Y>=3:names.update(dict(zip(p,np.bincount(a.flat))))
  out[k]=h
 print(n,len(out),'bad',bad[:6],flush=True)
 return n,out,names
if __name__=='__main__':
 with mp.Pool(5) as pool:r=pool.map(scanone,area)
 h={};a=collections.Counter()
 for n,o,b in r:
  h[n]=o;a.update(b)
 print(a.most_common(100));pickle.dump(h,open('h','wb'))



