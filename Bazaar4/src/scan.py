from check import *
import pickle,collections
v,p,H,P=pickle.load(open('city.dat','rb'))
from base import ox,oy,oz,dirs
for i,(n,k) in enumerate(p):
 if n.endswith('_bed'):
  dx,dz=dirs[k['facing']];s=1 if k['part']=='foot' else -1
  for h,b,a in zip(*np.where(v==i)):
   if p[v[h,b+s*dz,a+s*dx]][0]!=n:print('BED',a,b,h)
for i in [28,29]:
 d=(world/'region'/filename(i)).read_bytes()
 counts=collections.Counter()
 for k in range(1024):
  x=512*i+k%32*16;z=-3072+k//32*16
  if not(14620<=x<=15060 and -2976<=z<=-2700):continue
  c=parse(rec(d,k));counts[str(c['Status']),int(c['DataVersion']),len(c['sections'])]+=1
  for s in c['sections']:
   if s['Y']>=27:
    if any(b['Name']!='minecraft:air' for b in s['block_states']['palette']):print(x,z,s['Y'],'occupied')
 print(counts)
print(collections.Counter([n.split(':')[0] for n in set(n for n,k in p)]))
